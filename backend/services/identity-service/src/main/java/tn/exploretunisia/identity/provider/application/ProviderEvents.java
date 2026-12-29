package tn.exploretunisia.identity.provider.application;

import com.fasterxml.jackson.annotation.JsonInclude;
import org.slf4j.MDC;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import tn.exploretunisia.commons.event.EventEnvelope;
import tn.exploretunisia.commons.outbox.OutboxRecorder;
import tn.exploretunisia.commons.web.CorrelationIdFilter;
import tn.exploretunisia.identity.provider.adapter.out.persistence.ProviderProfileRepository;
import tn.exploretunisia.identity.provider.domain.ProviderProfile;

import java.time.Instant;
import java.util.UUID;

/** All events of a provider, in order, on one topic. Each carries the whole public state. */
@Component
public class ProviderEvents {

    static final String TOPIC = "identity.provider.v1";
    /** @param documentsUntil only of a reminder */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    record State(UUID providerId, UUID userId, String businessName, String status, boolean staysAllowed, Instant documentsUntil) {
    }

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

    /** Documents of a draft that nobody touches are deleted at that moment. */
    void draftForgotten(ProviderProfile provider, boolean stays, Instant documentsUntil) {
        publish(stays ? "provider.stays-reminder.v1" : "provider.application.reminder.v1", provider, documentsUntil);
    }

    /** No contact details: other services only need the name shown to travelers. */
    public void publish(String eventType, ProviderProfile changed) {
        publish(eventType, changed, null);
    }

    private void publish(String eventType, ProviderProfile changed, Instant documentsUntil) {
        // Written first, because writing is what raises the version.
        ProviderProfile provider = providers.saveAndFlush(changed);
        String id = provider.getId().toString();
        outbox.record(TOPIC, AGGREGATE_TYPE, id, EventEnvelope.of(eventType, 1, id, provider.getVersion(),
                MDC.get(CorrelationIdFilter.MDC_KEY), new State(provider.getId(), provider.getKeycloakUserId(),
                        provider.getBusinessName(), provider.getStatus().name(), provider.isStaysAllowed(), documentsUntil)));
    }
}
