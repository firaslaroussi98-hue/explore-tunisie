package tn.exploretunisia.commons.outbox;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tn.exploretunisia.commons.event.EventEnvelope;
import tools.jackson.databind.json.JsonMapper;

import java.time.ZoneOffset;

/**
 * Writes an event to the service's {@code outbox_event} table in the caller's transaction,
 * so an event exists if and only if the change it describes was committed.
 */
public class OutboxRecorder {

    private final JdbcClient jdbc;
    private final JsonMapper json;

    public OutboxRecorder(JdbcClient jdbc, JsonMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void record(String aggregateType, String aggregateId, EventEnvelope<?> envelope) {
        insert(null, aggregateType, aggregateId, envelope);
    }

    /** Sends all events of an aggregate to one topic, where they stay in order. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void record(String topic, String aggregateType, String aggregateId, EventEnvelope<?> envelope) {
        insert(topic, aggregateType, aggregateId, envelope);
    }

    private void insert(String topic, String aggregateType, String aggregateId, EventEnvelope<?> envelope) {
        jdbc.sql("""
                        INSERT INTO outbox_event
                            (id, aggregate_type, aggregate_id, event_type, payload, correlation_id, occurred_at, topic)
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                        """)
                .params(envelope.eventId(), aggregateType, aggregateId, envelope.eventType(),
                        json.writeValueAsString(envelope), envelope.correlationId(),
                        envelope.occurredAt().atOffset(ZoneOffset.UTC), topic)
                .update();
    }
}
