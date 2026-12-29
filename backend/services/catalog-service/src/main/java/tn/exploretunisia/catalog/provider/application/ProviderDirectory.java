package tn.exploretunisia.catalog.provider.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.exploretunisia.catalog.provider.adapter.out.persistence.ProviderCopyRepository;
import tn.exploretunisia.commons.event.ProcessedEvents;

import java.util.UUID;

@Service
public class ProviderDirectory {

    private final ProviderCopyRepository providers;
    private final ProcessedEvents processed;

    public ProviderDirectory(ProviderCopyRepository providers, ProcessedEvents processed) {
        this.providers = providers;
        this.processed = processed;
    }

    @Transactional
    public void providerChanged(UUID eventId, UUID providerId, long version, String businessName, String status, boolean staysAllowed) {
        if (processed.isNew(eventId)) {
            providers.saveUnlessOlder(providerId, businessName, status, staysAllowed, version);
        }
    }
}
