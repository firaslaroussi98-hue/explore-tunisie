package tn.exploretunisia.identity.user.application;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.exploretunisia.identity.shared.error.ResourceNotFoundException;
import tn.exploretunisia.identity.shared.security.CurrentPrincipal;
import tn.exploretunisia.identity.user.adapter.out.persistence.UserProfileRepository;
import tn.exploretunisia.identity.user.domain.UserDomainException;
import tn.exploretunisia.identity.user.domain.UserProfile;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

@Service
@Transactional
public class UserService {

    private final UserProfileRepository userRepository;
    private final CurrentPrincipal currentPrincipal;
    private final Clock clock;

    public UserService(UserProfileRepository userRepository,
                       CurrentPrincipal currentPrincipal,
                       Clock clock) {
        this.userRepository = userRepository;
        this.currentPrincipal = currentPrincipal;
        this.clock = clock;
    }

    /**
     * Creates the application profile for the authenticated identity. The Keycloak subject is
     * taken from the verified token, never from the request body. Registration is idempotent:
     * a second call for the same identity returns the existing profile instead of failing.
     */
    public UserProfile registerCurrentUser(String email, String firstName, String lastName, String language) {
        UUID keycloakUserId = currentPrincipal.userId();
        Instant now = Instant.now(clock);

        return userRepository.findByKeycloakUserId(keycloakUserId)
                .orElseGet(() -> createProfile(keycloakUserId, email, firstName, lastName, language, now));
    }

    private UserProfile createProfile(UUID keycloakUserId, String email, String firstName,
                                      String lastName, String language, Instant now) {
        if (userRepository.existsByEmail(email.toLowerCase())) {
            throw UserDomainException.emailConflict(email);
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
                .orElseThrow(() -> ResourceNotFoundException.userNotFound(id));
    }

    @Transactional(readOnly = true)
    public UserProfile getCurrentUser() {
        UUID keycloakUserId = currentPrincipal.userId();
        return userRepository.findByKeycloakUserId(keycloakUserId)
                .orElseThrow(() -> ResourceNotFoundException.userNotFound(keycloakUserId));
    }

    public UserProfile updateCurrentUser(String email, String firstName, String lastName, String language) {
        Instant now = Instant.now(clock);
        UserProfile user = getCurrentUser();

        if (email != null && !email.isBlank() && !email.equalsIgnoreCase(user.getEmail())
                && userRepository.existsByEmail(email.toLowerCase())) {
            throw UserDomainException.emailConflict(email);
        }

        user.updateProfile(email, firstName, lastName, language, now);
        return userRepository.save(user);
    }
}
