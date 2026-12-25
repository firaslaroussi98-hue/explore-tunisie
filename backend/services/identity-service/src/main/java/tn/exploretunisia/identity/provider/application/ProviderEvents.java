package tn.exploretunisia.identity.provider.application;

import org.slf4j.MDC;
import org.springframework.stereotype.Component;
import tn.exploretunisia.commons.event.EventEnvelope;
import tn.exploretunisia.commons.outbox.OutboxRecorder;
import tn.exploretunisia.commons.web.CorrelationIdFilter;
import tn.exploretunisia.identity.provider.adapter.out.persistence.ProviderProfileRepository;
import tn.exploretunisia.identity.provider.domain.ProviderProfile;

import java.util.Map;

/** All events of a provider, in order, on one topic. Each carries the whole public state. */
@Component
class ProviderEvents {

    static final String TOPIC = "identity.provider.v1";
    private static final String AGGREGATE_TYPE = "Provider";

    private final ProviderProfileRepository providers;
    private final OutboxRecorder outbox;

    ProviderEvents(ProviderProfileRepository providers, OutboxRecorder outbox) {
        this.providers = providers;
        this.outbox = outbox;
    }

    /** No contact details: other services only need the name shown to travelers. */
    void publish(String eventType, ProviderProfile changed) {
        // Written first, because writing is what raises the version.
        ProviderProfile provider = providers.saveAndFlush(changed);
        String id = provider.getId().toString();
        outbox.record(TOPIC, AGGREGATE_TYPE, id, EventEnvelope.of(eventType, 1, id, provider.getVersion(),
                MDC.get(CorrelationIdFilter.MDC_KEY), Map.of(
                        "providerId", id,
                        "userId", provider.getKeycloakUserId().toString(),
                        "businessName", provider.getBusinessName(),
                        "status", provider.getStatus().name())));
    }
}
