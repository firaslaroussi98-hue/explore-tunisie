package tn.exploretunisia.payment.shared.outbox;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;
import tn.exploretunisia.commons.event.EventEnvelope;
import tn.exploretunisia.payment.payment.application.port.out.DomainEventPublisher;

@Component
public class OutboxRecorder implements DomainEventPublisher {

    private final OutboxEventRepository repository;
    private final ObjectMapper objectMapper;

    public OutboxRecorder(OutboxEventRepository repository, ObjectMapper objectMapper) {
        this.repository = repository;
        this.objectMapper = objectMapper;
    }

    @Override
    public void publish(String aggregateType, String aggregateId, EventEnvelope<?> envelope) {
        try {
            String payload = objectMapper.writeValueAsString(envelope);
            repository.save(OutboxEvent.create(
                    envelope.eventId(), aggregateType, aggregateId, envelope.eventType(),
                    payload, envelope.correlationId(), envelope.occurredAt()));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Failed to serialize event " + envelope.eventType(), e);
        }
    }
}
