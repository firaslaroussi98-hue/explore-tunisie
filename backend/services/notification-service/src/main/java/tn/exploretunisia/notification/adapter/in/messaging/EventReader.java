package tn.exploretunisia.notification.adapter.in.messaging;

import org.springframework.stereotype.Component;
import tn.exploretunisia.commons.event.EventEnvelope;
import tools.jackson.databind.JavaType;
import tools.jackson.databind.json.JsonMapper;

/** Reads event payloads. An unreadable event throws, so it ends in the dead-letter topic. */
@Component
class EventReader {

    private final JsonMapper json;

    EventReader(JsonMapper json) {
        this.json = json;
    }

    <T> T payload(String message, Class<T> payloadType) {
        JavaType type = json.getTypeFactory().constructParametricType(EventEnvelope.class, payloadType);
        EventEnvelope<T> envelope = json.readValue(message, type);
        if (envelope.payload() == null) {
            throw new IllegalArgumentException("Event has no payload");
        }
        return envelope.payload();
    }
}
