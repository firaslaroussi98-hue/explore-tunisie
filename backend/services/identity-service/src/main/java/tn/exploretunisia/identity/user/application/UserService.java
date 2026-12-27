package tn.exploretunisia.identity.user.application;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tn.exploretunisia.commons.error.ResourceNotFoundException;
import tn.exploretunisia.commons.security.CurrentPrincipal;
import tn.exploretunisia.identity.user.adapter.out.persistence.UserProfileRepository;
import tn.exploretunisia.identity.user.domain.UserDomainException;
import tn.exploretunisia.identity.user.domain.UserProfile;

import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

@Service
@Transactional
public class UserService {

    private static final Logger log = LoggerFactory.getLogger(UserService.class);

    private final UserProfileRepository userRepository;
    private final LoginAddresses addresses;
    private final CurrentPrincipal currentPrincipal;
    private final Clock clock;

    public UserService(UserProfileRepository userRepository,
                       LoginAddresses addresses,
                       CurrentPrincipal currentPrincipal,
                       Clock clock) {
        this.userRepository = userRepository;
        this.addresses = addresses;
        this.currentPrincipal = currentPrincipal;
        this.clock = clock;
    }

    /**
     * Creates the application profile for the authenticated identity. The Keycloak subject is
     * and the email are taken from the verified token, never from the request body. Registration is
     * idempotent: a second call for the same identity returns the existing profile, with the
     * address that Keycloak has verified since.
     *
     * <p>No surrounding transaction: PostgreSQL refuses every query after a failed insert, so the
     * profile created by a simultaneous call has to be read in a new one.</p>
     */
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public UserProfile registerCurrentUser(String firstName, String lastName, String language) {
        UUID keycloakUserId = currentPrincipal.userId();
        Instant now = Instant.now(clock);

        return userRepository.findByKeycloakUserId(keycloakUserId).map(UserService::requireOpen).map(this::followAddress)
                .orElseGet(() -> createProfile(keycloakUserId, currentPrincipal.verifiedEmail()
                        .orElseThrow(UserDomainException::emailNotVerified), firstName != null ? firstName : currentPrincipal.firstName(),
                        lastName != null ? lastName : currentPrincipal.lastName(), language, now));
    }

    private static UserProfile requireOpen(UserProfile profile) {
        if (profile.isClosed()) {
            throw UserDomainException.closed();
        }
        return profile;
    }

    /** An address that another account still holds is left alone: it must not keep anybody from their own page. */
    private UserProfile followAddress(UserProfile profile) {
        String email = currentPrincipal.verifiedEmail().map(String::toLowerCase).orElse(profile.getEmail());
        if (email.equals(profile.getEmail()) || userRepository.existsByEmail(email) && !free(email)) {
            return profile;
        }
        profile.updateProfile(email, null, null, null, Instant.now(clock));
        return userRepository.saveAndFlush(profile);
    }

    /**
     * The login server gives an address to one person only. When another profile still has it, its owner has moved to a
     * new one without visiting us since, so that profile follows first.
     */
    private boolean free(String email) {
        try {
            return userRepository.findByEmail(email).map(holder -> {
                String moved = addresses.verifiedAddressOf(holder.getKeycloakUserId()).map(String::toLowerCase).orElse(email);
                if (moved.equals(email)) {
                    return false;
                }
                holder.updateProfile(moved, null, null, null, Instant.now(clock));
                userRepository.saveAndFlush(holder);
                return true;
            }).orElse(false);
        } catch (RuntimeException ex) {
            log.warn("The address of a profile could not follow the login server: {}", ex.getClass().getName());
            return false;
        }
    }

    private UserProfile createProfile(UUID keycloakUserId, String email, String firstName,
                                      String lastName, String language, Instant now) {
        String address = email.toLowerCase();
        if (userRepository.existsByEmail(address)) {
            free(address);
        }
        try {
            return userRepository.saveAndFlush(
                    UserProfile.create(keycloakUserId, email, firstName, lastName, language, now));
        } catch (DataIntegrityViolationException ex) {
            // Concurrent registration for the same identity or email: resolve idempotently if
            // the identity now exists, otherwise surface a domain conflict.
            return userRepository.findByKeycloakUserId(keycloakUserId)
                    .orElseThrow(() -> UserDomainException.emailConflict(email));
        }
    }

    @Transactional(readOnly = true)
    public UserProfile getById(UUID id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User", id));
    }

    @Transactional(readOnly = true)
    public UserProfile getCurrentUser() {
        UUID keycloakUserId = currentPrincipal.userId();
        return userRepository.findByKeycloakUserId(keycloakUserId).filter(user -> !user.isClosed())
                .orElseThrow(() -> new ResourceNotFoundException("User", keycloakUserId));
    }

    /** For what must not happen while the account is being closed. */
    @Transactional(propagation = Propagation.MANDATORY)
    public Optional<UserProfile> holdOpen(UUID keycloakUserId) {
        return userRepository.lock(keycloakUserId).map(UserService::requireOpen);
    }

    /** The email follows the one verified by Keycloak, which is where a user changes it. */
    public UserProfile updateCurrentUser(String firstName, String lastName, String language) {
        Instant now = Instant.now(clock);
        UserProfile user = getCurrentUser();
        String email = currentPrincipal.verifiedEmail().orElse(null);

        // The name has already changed in the login server. The next visit sorts out the address.
        if (email != null && !email.equalsIgnoreCase(user.getEmail()) && userRepository.existsByEmail(email.toLowerCase())) {
            email = null;
        }

        user.updateProfile(email, firstName, lastName, language, now);
        return userRepository.save(user);
    }
}
