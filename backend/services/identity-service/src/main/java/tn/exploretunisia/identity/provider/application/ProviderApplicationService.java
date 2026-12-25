package tn.exploretunisia.identity.provider.application;

import org.slf4j.MDC;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.exploretunisia.commons.audit.AuditRecorder;
import tn.exploretunisia.commons.error.ResourceNotFoundException;
import tn.exploretunisia.commons.event.EventEnvelope;
import tn.exploretunisia.commons.outbox.OutboxRecorder;
import tn.exploretunisia.commons.security.CurrentPrincipal;
import tn.exploretunisia.commons.web.CorrelationIdFilter;
import tn.exploretunisia.identity.provider.adapter.out.persistence.ProviderApplicationRepository;
import tn.exploretunisia.identity.provider.adapter.out.persistence.ProviderDocumentRepository;
import tn.exploretunisia.identity.provider.adapter.out.persistence.ProviderProfileRepository;
import tn.exploretunisia.identity.provider.domain.DocumentType;
import tn.exploretunisia.identity.provider.domain.ProviderApplication;
import tn.exploretunisia.identity.provider.domain.ProviderDocument;
import tn.exploretunisia.identity.provider.domain.ProviderDomainException;
import tn.exploretunisia.identity.provider.domain.ProviderProfile;
import tn.exploretunisia.identity.user.application.UserService;
import tn.exploretunisia.identity.user.domain.UserProfile;

import java.time.Clock;
import java.time.Instant;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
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
    private final UserService users;
    private final CurrentPrincipal currentPrincipal;
    private final OutboxRecorder outbox;
    private final AuditRecorder audit;
    private final Clock clock;

    public ProviderApplicationService(ProviderProfileRepository providers, ProviderApplicationRepository applications,
                                      ProviderDocumentRepository documents, UserService users,
                                      CurrentPrincipal currentPrincipal, OutboxRecorder outbox, AuditRecorder audit,
                                      Clock clock) {
        this.providers = providers;
        this.applications = applications;
        this.documents = documents;
        this.users = users;
        this.currentPrincipal = currentPrincipal;
        this.outbox = outbox;
        this.audit = audit;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public Details getOwn() {
        return details(own());
    }

    /** Creates the draft the first time, and a new one after a rejection. */
    public Details saveOwn(Business business) {
        Instant now = Instant.now(clock);
        ProviderProfile provider = providers.findByUserProfileKeycloakUserId(currentPrincipal.userId()).orElse(null);
        if (provider == null) {
            UserProfile user = users.registerCurrentUser(null, null, null);
            provider = ProviderProfile.create(user, business.name(), business.contactEmail(), business.phone(),
                    business.address(), business.registrationNumber(), now);
        }
        Optional<ProviderApplication> latest = applications.findFirstByProviderIdOrderByCreatedAtDesc(provider.getId())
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

    public Details submitOwn() {
        ProviderApplication application = lock(own().getId());
        Set<DocumentType> ready = documents.findByApplicationIdOrderByCreatedAt(application.getId()).stream()
                .filter(ProviderDocument::isReady).map(ProviderDocument::getType)
                .collect(Collectors.toCollection(() -> EnumSet.noneOf(DocumentType.class)));
        application.submit(ready, Instant.now(clock));
        return details(application);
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

    public Details approve(UUID applicationId) {
        Instant now = Instant.now(clock);
        return decide(applicationId, "APPROVED", "provider.approved.v1", null, application -> {
            application.approve(now);
            provider(application.getProviderId()).activate(now);
        });
    }

    public Details reject(UUID applicationId, String reason) {
        return decide(applicationId, "REJECTED", "provider.application.rejected.v1", reason,
                application -> application.reject(reason, Instant.now(clock)));
    }

    public Details requestChanges(UUID applicationId, String reason) {
        return decide(applicationId, "CHANGES_REQUESTED", "provider.application.changes-requested.v1", reason,
                application -> application.requestChanges(reason, Instant.now(clock)));
    }

    public ProviderProfile suspend(UUID providerId, String reason) {
        if (reason == null || reason.isBlank()) {
            throw new ProviderDomainException("REASON_REQUIRED", "Say why the provider is suspended");
        }
        ProviderProfile provider = provider(providerId);
        requireOtherPerson(provider);
        provider.suspend(Instant.now(clock));
        audit.record("PROVIDER_SUSPENDED", AGGREGATE_TYPE, providerId, reason);
        publish("provider.suspended.v1", provider);
        return provider;
    }

    public ProviderProfile reactivate(UUID providerId) {
        ProviderProfile provider = provider(providerId);
        requireOtherPerson(provider);
        provider.reactivate(Instant.now(clock));
        audit.record("PROVIDER_REACTIVATED", AGGREGATE_TYPE, providerId, null);
        publish("provider.reactivated.v1", provider);
        return provider;
    }

    private Details decide(UUID applicationId, String action, String eventType, String reason,
                           Consumer<ProviderApplication> decision) {
        ProviderApplication application = lock(applicationId);
        requireOtherPerson(provider(application.getProviderId()));
        decision.accept(application);
        audit.record("PROVIDER_APPLICATION_" + action, "ProviderApplication", applicationId, reason);
        publish(eventType, provider(application.getProviderId()));
        return details(application);
    }

    private void requireOtherPerson(ProviderProfile provider) {
        if (provider.isOwnedBy(currentPrincipal.userId())) {
            throw new ProviderDomainException("OWN_APPLICATION", "Another staff member must decide about your business");
        }
    }

    private ProviderApplication own() {
        UUID user = currentPrincipal.userId();
        return providers.findByUserProfileKeycloakUserId(user)
                .flatMap(provider -> applications.findFirstByProviderIdOrderByCreatedAtDesc(provider.getId()))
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

    /** No contact details: other services only need the name shown to travelers. */
    private void publish(String eventType, ProviderProfile provider) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("providerId", provider.getId().toString());
        payload.put("userId", provider.getKeycloakUserId().toString());
        payload.put("businessName", provider.getBusinessName());
        payload.put("status", provider.getStatus().name());
        outbox.record(AGGREGATE_TYPE, provider.getId().toString(), EventEnvelope.of(eventType, 1,
                provider.getId().toString(), MDC.get(CorrelationIdFilter.MDC_KEY), payload));
    }
}
