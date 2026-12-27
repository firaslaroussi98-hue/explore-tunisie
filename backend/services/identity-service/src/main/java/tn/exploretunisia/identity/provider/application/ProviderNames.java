package tn.exploretunisia.identity.provider.application;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.exploretunisia.commons.audit.AuditRecorder;
import tn.exploretunisia.commons.error.ResourceNotFoundException;
import tn.exploretunisia.commons.security.CurrentPrincipal;
import tn.exploretunisia.identity.provider.adapter.out.persistence.ProviderProfileRepository;
import tn.exploretunisia.identity.provider.domain.ProviderDomainException;
import tn.exploretunisia.identity.provider.domain.ProviderProfile;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

/** Staff read the new name of a business before travelers do: nobody may take the name of somebody else. */
@Service
@Transactional
public class ProviderNames {

    private final ProviderProfileRepository providers;
    private final CurrentPrincipal currentPrincipal;
    private final ProviderEvents events;
    private final AuditRecorder audit;
    private final Clock clock;

    ProviderNames(ProviderProfileRepository providers, CurrentPrincipal currentPrincipal, ProviderEvents events, AuditRecorder audit,
                  Clock clock) {
        this.providers = providers;
        this.currentPrincipal = currentPrincipal;
        this.events = events;
        this.audit = audit;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public Page<ProviderProfile> waiting(Pageable pageable) {
        return providers.findByProposedNameNotNullOrderByNameProposedAt(pageable);
    }

    public void accept(UUID id, String name) {
        ProviderProfile provider = ofSomebodyElse(id);
        provider.acceptName(name, Instant.now(clock));
        decided("PROVIDER_NAME_ACCEPTED", "provider.name-accepted.v1", provider);
    }

    public void refuse(UUID id, String name, String reason) {
        ProviderProfile provider = ofSomebodyElse(id);
        provider.refuseName(name, reason, Instant.now(clock));
        decided("PROVIDER_NAME_REFUSED", "provider.name-refused.v1", provider);
    }

    /** Without the name: it can be the one of a person, and a log entry can never be erased. */
    private void decided(String action, String event, ProviderProfile provider) {
        audit.record(action, "Provider", provider.getId(), null);
        events.publish(event, provider);
    }

    private ProviderProfile ofSomebodyElse(UUID id) {
        ProviderProfile provider = providers.findById(id).orElseThrow(() -> new ResourceNotFoundException("Provider", id));
        if (provider.isOwnedBy(currentPrincipal.userId())) {
            throw new ProviderDomainException("OWN_APPLICATION", "Another staff member must decide about your business");
        }
        return provider;
    }
}
