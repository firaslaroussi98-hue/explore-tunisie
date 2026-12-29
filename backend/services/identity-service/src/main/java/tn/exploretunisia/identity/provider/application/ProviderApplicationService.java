package tn.exploretunisia.identity.provider.application;

import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.exploretunisia.commons.audit.AuditRecorder;
import tn.exploretunisia.commons.error.ResourceNotFoundException;
import tn.exploretunisia.commons.security.CurrentPrincipal;
import tn.exploretunisia.identity.partner.adapter.out.persistence.PartnerProfileRepository;
import tn.exploretunisia.identity.partner.domain.PartnerProfile;
import tn.exploretunisia.identity.provider.adapter.out.persistence.ProviderApplicationRepository;
import tn.exploretunisia.identity.provider.adapter.out.persistence.ProviderDocumentRepository;
import tn.exploretunisia.identity.provider.adapter.out.persistence.ProviderProfileRepository;
import tn.exploretunisia.identity.provider.domain.DocumentType;
import tn.exploretunisia.identity.provider.domain.ProviderApplication;
import tn.exploretunisia.identity.provider.domain.ProviderApplication.Purpose;
import tn.exploretunisia.identity.provider.domain.ProviderDocument;
import tn.exploretunisia.identity.provider.domain.ProviderDomainException;
import tn.exploretunisia.identity.provider.domain.ProviderProfile;
import tn.exploretunisia.identity.user.application.UserService;
import tn.exploretunisia.identity.user.domain.UserProfile;

import java.time.Clock;
import java.time.Instant;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/** From a first draft to the decision, and later the suspension of a provider. */
@Service
@Transactional
public class ProviderApplicationService {

    private static final String AGGREGATE_TYPE = "Provider";

    public record Business(String name, String contactEmail, String phone, String address,
                           String registrationNumber, String description, boolean offersSeaActivities) {
    }

    public record Details(ProviderApplication application, ProviderProfile provider, List<ProviderDocument> documents) {
    }

    private final ProviderProfileRepository providers;
    private final ProviderApplicationRepository applications;
    private final ProviderDocumentRepository documents;
    private final PartnerProfileRepository partners;
    private final UserService users;
    private final CurrentPrincipal currentPrincipal;
    private final ProviderEvents events;
    private final AuditRecorder audit;
    private final Clock clock;

    public ProviderApplicationService(ProviderProfileRepository providers, ProviderApplicationRepository applications,
                                      ProviderDocumentRepository documents, PartnerProfileRepository partners, UserService users,
                                      CurrentPrincipal currentPrincipal, ProviderEvents events, AuditRecorder audit,
                                      Clock clock) {
        this.providers = providers;
        this.applications = applications;
        this.documents = documents;
        this.partners = partners;
        this.users = users;
        this.currentPrincipal = currentPrincipal;
        this.events = events;
        this.audit = audit;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public Details getOwn() {
        return details(own(Purpose.BUSINESS));
    }

    /** Creates the draft the first time, and a new one after a rejection. The profile of the person must exist already. */
    public Details saveOwn(Business business) {
        Instant now = Instant.now(clock);
        UserProfile user = users.holdOpen(currentPrincipal.userId())
                .orElseThrow(() -> new ResourceNotFoundException("User", currentPrincipal.userId()));
        requireNoPartner();
        ProviderProfile provider = providers.findByUserProfileKeycloakUserId(currentPrincipal.userId()).orElse(null);
        if (provider == null) {
            provider = ProviderProfile.create(user, business.name(), business.contactEmail(), business.phone(),
                    business.address(), business.registrationNumber(), now);
        }
        Optional<ProviderApplication> latest = applications.findFirstByProviderIdAndPurposeOrderByCreatedAtDesc(provider.getId(), Purpose.BUSINESS)
                .flatMap(found -> applications.lock(found.getId()));
        ProviderApplication application;
        if (latest.isEmpty() || latest.get().getStatus() == ProviderApplication.Status.REJECTED) {
            application = ProviderApplication.draft(provider.getId(), business.offersSeaActivities(), now);
        } else {
            application = latest.get();
            application.change(business.offersSeaActivities(), now);
        }
        provider.complete(business.name(), business.contactEmail(), business.phone(), business.address(),
                business.registrationNumber(), business.description(), now);
        providers.saveAndFlush(provider);
        return details(applications.saveAndFlush(application));
    }

    @Transactional(readOnly = true)
    public Details getStays() {
        return details(own(Purpose.STAYS));
    }

    /** The draft that is open, or a new one after a refusal or a withdrawal. */
    public Details startStays() {
        UUID user = currentPrincipal.userId();
        users.holdOpen(user);
        ProviderProfile provider = providers.findByUserProfileKeycloakUserId(user)
                .orElseThrow(() -> new ResourceNotFoundException("Provider", user));
        if (!provider.isActive()) {
            throw new ProviderDomainException("PROVIDER_STATE_CONFLICT", "Only an active provider can ask for this");
        }
        return details(applications.findFirstByProviderIdAndPurposeOrderByCreatedAtDesc(provider.getId(), Purpose.STAYS)
                .filter(latest -> latest.getStatus() != ProviderApplication.Status.REJECTED)
                .orElseGet(() -> applications.saveAndFlush(ProviderApplication.forStays(provider.getId(), Instant.now(clock)))));
    }

    public Details submitOwn() {
        return submit(Purpose.BUSINESS);
    }

    public Details submitStays() {
        return submit(Purpose.STAYS);
    }

    private Details submit(Purpose purpose) {
        users.holdOpen(currentPrincipal.userId());
        requireNoPartner();
        ProviderApplication application = lock(own(purpose).getId());
        Set<DocumentType> ready = documents.findByApplicationIdOrderByCreatedAt(application.getId()).stream()
                .filter(ProviderDocument::isReady).map(ProviderDocument::getType)
                .collect(Collectors.toCollection(() -> EnumSet.noneOf(DocumentType.class)));
        application.submit(ready, Instant.now(clock));
        return details(applications.saveAndFlush(application));
    }

    @Transactional(readOnly = true)
    public Page<Details> list(ProviderApplication.Status status, Pageable pageable) {
        return applications.findByStatusOrderBySubmittedAtAsc(status, pageable).map(this::details);
    }

    @Transactional(readOnly = true)
    public Details get(UUID applicationId) {
        return details(applications.findById(applicationId)
                .orElseThrow(() -> new ResourceNotFoundException("ProviderApplication", applicationId)));
    }

    public Details approve(UUID applicationId, long version) {
        Instant now = Instant.now(clock);
        return decide(applicationId, version, "APPROVED", "approved", application -> {
            application.approve(now);
            ProviderProfile provider = provider(application.getProviderId());
            if (application.getPurpose() == Purpose.STAYS) {
                provider.allowStays(now);
            } else {
                provider.activate(now);
            }
        });
    }

    public Details reject(UUID applicationId, long version, String reason) {
        return decide(applicationId, version, "REJECTED", "rejected",
                application -> application.reject(reason, Instant.now(clock)));
    }

    public Details requestChanges(UUID applicationId, long version, String reason) {
        return decide(applicationId, version, "CHANGES_REQUESTED", "changes-requested",
                application -> application.requestChanges(reason, Instant.now(clock)));
    }

    /** Its trips with nights disappear and cannot be booked. What is booked stays, as after a suspension. */
    public Details withdrawStays(UUID providerId, String reason) {
        ProviderProfile provider = provider(providerId);
        requireOtherPerson(provider);
        ProviderApplication application = applications.findFirstByProviderIdAndPurposeOrderByCreatedAtDesc(providerId, Purpose.STAYS)
                .flatMap(latest -> applications.lock(latest.getId()))
                .orElseThrow(() -> new ResourceNotFoundException("ProviderApplication", providerId));
        Instant now = Instant.now(clock);
        application.withdraw(reason, now);
        provider.forbidStays(now);
        audit.record("PROVIDER_STAYS_WITHDRAWN", "ProviderApplication", application.getId(), null);
        events.publish("provider.stays-withdrawn.v1", provider);
        return details(applications.saveAndFlush(application));
    }

    public ProviderProfile suspend(UUID providerId, String reason) {
        if (reason == null || reason.isBlank()) {
            throw new ProviderDomainException("REASON_REQUIRED", "Say why the provider is suspended");
        }
        ProviderProfile provider = provider(providerId);
        requireOtherPerson(provider);
        provider.suspend(Instant.now(clock));
        audit.record("PROVIDER_SUSPENDED", AGGREGATE_TYPE, providerId, reason);
        events.publish("provider.suspended.v1", provider);
        return provider;
    }

    public ProviderProfile reactivate(UUID providerId) {
        ProviderProfile provider = provider(providerId);
        requireOtherPerson(provider);
        provider.reactivate(Instant.now(clock));
        audit.record("PROVIDER_REACTIVATED", AGGREGATE_TYPE, providerId, null);
        events.publish("provider.reactivated.v1", provider);
        return provider;
    }

    private Details decide(UUID applicationId, long version, String action, String event,
                           Consumer<ProviderApplication> decision) {
        ProviderApplication application = lock(applicationId);
        requireOtherPerson(provider(application.getProviderId()));
        application.requireWaiting();
        // It may have been sent back, changed and submitted again since the staff member read it.
        if (application.getVersion() != version) {
            throw new OptimisticLockingFailureException("Application " + applicationId + " changed since it was read");
        }
        decision.accept(application);
        // Without the reason: it is about a person, stays with the application and is erased with the account. A log entry never could be.
        boolean stays = application.getPurpose() == Purpose.STAYS;
        audit.record((stays ? "PROVIDER_STAYS_" : "PROVIDER_APPLICATION_") + action, "ProviderApplication", applicationId, null);
        events.publish(eventType(stays, event), provider(application.getProviderId()));
        return details(applications.saveAndFlush(application));
    }

    private static String eventType(boolean stays, String event) {
        if (stays) {
            return "provider.stays-" + event + ".v1";
        }
        return "approved".equals(event) ? "provider.approved.v1" : "provider.application." + event + ".v1";
    }

    /** With its own link a provider would take back a part of our commission. */
    private void requireNoPartner() {
        if (partners.existsByUserProfileKeycloakUserIdAndStatusNot(currentPrincipal.userId(), PartnerProfile.Status.REFUSED)) {
            throw new ProviderDomainException("ALREADY_PARTNER", "One account cannot be both a provider and a partner");
        }
    }

    private void requireOtherPerson(ProviderProfile provider) {
        if (provider.isOwnedBy(currentPrincipal.userId())) {
            throw new ProviderDomainException("OWN_APPLICATION", "Another staff member must decide about your business");
        }
    }

    private ProviderApplication own(Purpose purpose) {
        UUID user = currentPrincipal.userId();
        return providers.findByUserProfileKeycloakUserId(user)
                .flatMap(provider -> applications.findFirstByProviderIdAndPurposeOrderByCreatedAtDesc(provider.getId(), purpose))
                .orElseThrow(() -> new ResourceNotFoundException("ProviderApplication", user));
    }

    private ProviderApplication lock(UUID applicationId) {
        return applications.lock(applicationId)
                .orElseThrow(() -> new ResourceNotFoundException("ProviderApplication", applicationId));
    }

    private ProviderProfile provider(UUID providerId) {
        return providers.findById(providerId)
                .orElseThrow(() -> new ResourceNotFoundException("Provider", providerId));
    }

    private Details details(ProviderApplication application) {
        return new Details(application, provider(application.getProviderId()),
                documents.findByApplicationIdAndStatusNotOrderByCreatedAt(application.getId(),
                        ProviderDocument.Status.DELETING));
    }
}
