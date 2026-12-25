package tn.exploretunisia.identity.shared.outbox;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;
import tn.exploretunisia.commons.event.EventEnvelope;

import java.util.UUID;

/**
 * Records an event to the outbox table. Called inside the same database transaction as the
 * domain change so the event is persisted atomically with the state change.
 */
@Component
public class OutboxRecorder {

    private final OutboxEventRepository repository;
    private final ObjectMapper objectMapper;

    public OutboxRecorder(OutboxEventRepository repository, ObjectMapper objectMapper) {
        this.repository = repository;
        this.objectMapper = objectMapper;
    }

    public void record(String aggregateType, String aggregateId, EventEnvelope<?> envelope) {
        try {
            String payload = objectMapper.writeValueAsString(envelope);
            OutboxEvent event = OutboxEvent.create(
                    UUID.randomUUID(),
                    aggregateType,
                    aggregateId,
                    envelope.eventType(),
                    payload,
                    envelope.correlationId(),
                    envelope.occurredAt()
            );
            repository.save(event);
        } catch (Exception e) {
            throw new RuntimeException("Failed to record outbox event", e);
        }
    }
}