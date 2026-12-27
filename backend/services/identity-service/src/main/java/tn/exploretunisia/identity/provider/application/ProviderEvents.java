package tn.exploretunisia.identity.provider.application;

import org.slf4j.MDC;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import tn.exploretunisia.commons.event.EventEnvelope;
import tn.exploretunisia.commons.outbox.OutboxRecorder;
import tn.exploretunisia.commons.web.CorrelationIdFilter;
import tn.exploretunisia.identity.provider.adapter.out.persistence.ProviderProfileRepository;
import tn.exploretunisia.identity.provider.domain.ProviderProfile;

import java.util.Map;

/** All events of a provider, in order, on one topic. Each carries the whole public state. */
@Component
public class ProviderEvents {

    static final String TOPIC = "identity.provider.v1";
    private static final String AGGREGATE_TYPE = "Provider";

    private final ProviderProfileRepository providers;
    private final OutboxRecorder outbox;
    private final JdbcClient jdbc;

    ProviderEvents(ProviderProfileRepository providers, OutboxRecorder outbox, JdbcClient jdbc) {
        this.providers = providers;
        this.outbox = outbox;
        this.jdbc = jdbc;
    }

    /** The copies of the name in other services become empty like the profile, and what was sent with it is forgotten here. */
    public void erased(ProviderProfile provider) {
        jdbc.sql("UPDATE outbox_event SET payload = '{}' WHERE topic = ? AND aggregate_id = ? AND published_at IS NOT NULL")
                .params(TOPIC, provider.getId().toString()).update();
        publish("provider.erased.v1", provider);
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
