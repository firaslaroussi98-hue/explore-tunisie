package tn.exploretunisia.commons.event;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.Instant;
import java.util.UUID;

/**
 * Standard Kafka event envelope shared by all producers/consumers.
 * The payload type is intentionally generic; each event contract defines its own
 * payload record and documents it under docs/events/.
 *
 * <p>Payloads must never contain unnecessary personal data.</p>
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record EventEnvelope<T>(
        UUID eventId,
        String eventType,
        int schemaVersion,
        Instant occurredAt,
        String aggregateId,
        Long aggregateVersion,
        String correlationId,
        T payload
) {

    public static <T> EventEnvelope<T> of(String eventType, int schemaVersion, String aggregateId,
                                          String correlationId, T payload) {
        return of(eventType, schemaVersion, aggregateId, null, correlationId, payload);
    }

    /** @param aggregateVersion grows with every change, so a consumer can ignore an older event */
    public static <T> EventEnvelope<T> of(String eventType, int schemaVersion, String aggregateId,
                                          Long aggregateVersion, String correlationId, T payload) {
        return new EventEnvelope<>(UUID.randomUUID(), eventType, schemaVersion, Instant.now(),
                aggregateId, aggregateVersion, correlationId, payload);
    }
}
