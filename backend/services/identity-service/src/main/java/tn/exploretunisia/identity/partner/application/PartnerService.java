package tn.exploretunisia.identity.partner.application;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.exploretunisia.commons.audit.AuditRecorder;
import tn.exploretunisia.commons.error.ResourceNotFoundException;
import tn.exploretunisia.commons.security.CurrentPrincipal;
import tn.exploretunisia.identity.partner.adapter.out.persistence.PartnerProfileRepository;
import tn.exploretunisia.identity.partner.domain.PartnerDomainException;
import tn.exploretunisia.identity.partner.domain.PartnerProfile;
import tn.exploretunisia.identity.provider.adapter.out.persistence.ProviderApplicationRepository;
import tn.exploretunisia.identity.provider.adapter.out.persistence.ProviderProfileRepository;
import tn.exploretunisia.identity.provider.domain.ProviderApplication;
import tn.exploretunisia.identity.provider.domain.ProviderProfile;
import tn.exploretunisia.identity.user.application.UserService;
import tn.exploretunisia.identity.user.domain.UserProfile;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/** A hotel asks to become a partner; the team accepts, refuses or suspends it. */
@Service
@Transactional
@EnableConfigurationProperties(PartnerProperties.class)
public class PartnerService {

    private static final String TYPE = "Partner";
    /** Without letters and digits that look alike on paper. */
    private static final String ALPHABET = "abcdefghjkmnpqrstuvwxyz23456789";
    private static final int CODE_LENGTH = 8;

    private final PartnerProfileRepository partners;
    private final ProviderProfileRepository providers;
    private final ProviderApplicationRepository providerApplications;
    private final UserService users;
    private final CurrentPrincipal currentPrincipal;
    private final PartnerEvents events;
    private final AuditRecorder audit;
    private final PartnerProperties properties;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();

    PartnerService(PartnerProfileRepository partners, ProviderProfileRepository providers, ProviderApplicationRepository providerApplications,
                   UserService users, CurrentPrincipal currentPrincipal, PartnerEvents events, AuditRecorder audit,
                   PartnerProperties properties, Clock clock) {
        this.partners = partners;
        this.providers = providers;
        this.providerApplications = providerApplications;
        this.users = users;
        this.currentPrincipal = currentPrincipal;
        this.events = events;
        this.audit = audit;
        this.properties = properties;
        this.clock = clock;
    }

    /** A newcomer hears at once that nobody can ask yet. Who already has an account still sees it. */
    @Transactional(readOnly = true)
    public PartnerProfile getOwn() {
        return partners.findByUserProfileKeycloakUserId(currentPrincipal.userId()).orElseGet(() -> {
            requireOpen();
            return own();
        });
    }

    /** The first request, a correction while it waits, or another one after a refusal. The profile of the person must exist already. */
    public PartnerProfile apply(PartnerProfile.Details details) {
        requireOpen();
        UUID id = currentPrincipal.userId();
        // Also held while somebody applies as a provider, so one account can never become both.
        UserProfile user = users.holdOpen(id).orElseThrow(() -> new ResourceNotFoundException("User", id));
        requireNoProvider(id);
        Instant now = Instant.now(clock);
        PartnerProfile partner = partners.findByUserProfileKeycloakUserId(id).orElse(null);
        if (partner == null) {
            return partners.saveAndFlush(PartnerProfile.submitted(user, details, now));
        }
        partner.submit(details, now);
        return partners.saveAndFlush(partner);
    }

    public PartnerProfile changeContact(String contactEmail, String phone, String address) {
        PartnerProfile partner = own();
        partner.changeContact(contactEmail, phone, address, Instant.now(clock));
        return partners.saveAndFlush(partner);
    }

    /** For a visitor who opened the link of a hotel. */
    @Transactional(readOnly = true)
    public PartnerProfile getPublic(String code) {
        return partners.findByCodeAndStatus(code, PartnerProfile.Status.ACTIVE).filter(partner -> properties.enabled())
                .orElseThrow(() -> new ResourceNotFoundException(TYPE, code));
    }

    @Transactional(readOnly = true)
    public Page<PartnerProfile> list(PartnerProfile.Status status, Pageable pageable) {
        return partners.findByStatusOrderBySubmittedAtAscId(status, pageable);
    }

    @Transactional(readOnly = true)
    public PartnerProfile get(UUID id) {
        return partners.findById(id).orElseThrow(() -> notFound(id));
    }

    public PartnerProfile accept(UUID id, long version) {
        requireOpen();
        // The database refuses a code that exists. With 31^8 of them that practically never happens, and accepting again helps.
        return decide(id, version, "PARTNER_ACCEPTED", "partner.accepted.v1", partner -> partner.accept(newCode(), Instant.now(clock)));
    }

    public PartnerProfile refuse(UUID id, long version, String reason) {
        return decide(id, version, "PARTNER_REFUSED", "partner.refused.v1", partner -> partner.refuse(reason, Instant.now(clock)));
    }

    public PartnerProfile suspend(UUID id, String reason) {
        return decide(id, null, "PARTNER_SUSPENDED", "partner.suspended.v1", partner -> partner.suspend(reason, Instant.now(clock)));
    }

    public PartnerProfile reactivate(UUID id) {
        requireOpen();
        return decide(id, null, "PARTNER_REACTIVATED", "partner.reactivated.v1", partner -> partner.reactivate(Instant.now(clock)));
    }

    /** @param version what the staff member read; the hotel may have corrected its request since. Null when that cannot matter */
    private PartnerProfile decide(UUID id, Long version, String action, String event, Consumer<PartnerProfile> decision) {
        PartnerProfile partner = partners.lock(id).orElseThrow(() -> notFound(id));
        if (partner.isOwnedBy(currentPrincipal.userId())) {
            throw new PartnerDomainException("OWN_APPLICATION", "Another staff member must decide about your business");
        }
        if (version != null && partner.getVersion() != version) {
            throw new OptimisticLockingFailureException("Partner " + id + " changed since it was read");
        }
        decision.accept(partner);
        // Without the reason: it is about a person and is erased with the account. A log entry never could be.
        audit.record(action, TYPE, id, null);
        return events.publish(event, partner);
    }

    /** A provider with its own link would take back a part of our commission. A draft or a refused request binds nobody. */
    private void requireNoProvider(UUID user) {
        providers.findByUserProfileKeycloakUserId(user).filter(provider -> provider.getStatus() != ProviderProfile.Status.APPLICANT
                || providerApplications.findFirstByProviderIdAndPurposeOrderByCreatedAtDesc(provider.getId(), ProviderApplication.Purpose.BUSINESS)
                .map(ProviderApplication::getStatus)
                .filter(state -> state != ProviderApplication.Status.DRAFT && state != ProviderApplication.Status.REJECTED).isPresent())
                .ifPresent(provider -> {
                    throw new PartnerDomainException("ALREADY_PROVIDER", "One account cannot be both a provider and a partner");
                });
    }

    private void requireOpen() {
        if (!properties.enabled()) {
            throw new PartnerDomainException("PARTNERS_NOT_OPEN", "The site does not take partners yet");
        }
    }

    private PartnerProfile own() {
        UUID user = currentPrincipal.userId();
        return partners.findByUserProfileKeycloakUserId(user).orElseThrow(() -> new ResourceNotFoundException("PartnerApplication", user));
    }

    private String newCode() {
        return random.ints(CODE_LENGTH, 0, ALPHABET.length()).mapToObj(ALPHABET::charAt).map(String::valueOf).collect(Collectors.joining());
    }

    private static ResourceNotFoundException notFound(UUID id) {
        return new ResourceNotFoundException(TYPE, id);
    }
}
