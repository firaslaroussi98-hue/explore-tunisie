package tn.exploretunisia.notification.adapter.in.messaging;

import org.springframework.stereotype.Component;
import tn.exploretunisia.commons.event.EventEnvelope;
import tn.exploretunisia.notification.application.EventMessages.Fact;
import tools.jackson.databind.JavaType;
import tools.jackson.databind.json.JsonMapper;

/** Reads event payloads. An unreadable event throws, so it ends in the list of failed events. */
@Component
class EventReader {

    private final JsonMapper json;

    EventReader(JsonMapper json) {
        this.json = json;
    }

    <T> EventEnvelope<T> read(String message, Class<T> payloadType) {
        JavaType type = json.getTypeFactory().constructParametricType(EventEnvelope.class, payloadType);
        EventEnvelope<T> envelope = json.readValue(message, type);
        if (envelope.eventId() == null || envelope.eventType() == null || envelope.occurredAt() == null
                || envelope.aggregateVersion() == null || envelope.payload() == null) {
            throw new IllegalArgumentException("Incomplete event " + envelope.eventId());
        }
        return envelope;
    }

    static Fact fact(EventEnvelope<?> event) {
        return new Fact(event.eventId(), event.eventType(), event.occurredAt());
    }
}
