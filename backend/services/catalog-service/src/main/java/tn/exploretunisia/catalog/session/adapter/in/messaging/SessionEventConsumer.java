package tn.exploretunisia.catalog.session.adapter.in.messaging;

import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tn.exploretunisia.catalog.session.application.SessionDirectory;
import tn.exploretunisia.commons.event.EventEnvelope;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

/** Every event of this topic carries the whole state, so its type does not matter here. */
@Component
public class SessionEventConsumer {

    private final SessionDirectory directory;
    private final JsonMapper json;

    public SessionEventConsumer(SessionDirectory directory, JsonMapper json) {
        this.directory = directory;
        this.json = json;
    }

    /** An unreadable event fails, so it ends in the list of failed events instead of being lost. */
    @KafkaListener(topics = "booking.availability.v1")
    public void onAvailabilityChanged(String message) {
        EventEnvelope<Payload> event = json.readValue(message, new TypeReference<>() {
        });
        Payload session = event.payload();
        if (event.eventId() == null || event.aggregateVersion() == null || session == null
                || session.sessionId() == null || session.activityId() == null || session.startAt() == null
                || session.status() == null || session.remaining() == null) {
            throw new IllegalArgumentException("Incomplete availability event " + event.eventId());
        }
        directory.availabilityChanged(event.eventId(), session.sessionId(), event.aggregateVersion(),
                session.activityId(), session.startAt(),
                session.bookingClosesAt() == null ? session.startAt().minus(12, ChronoUnit.HOURS) : session.bookingClosesAt(),
                session.status(), session.remaining(),
                session.capacity() == null ? 0 : session.capacity() - session.remaining());
    }

    /** @param bookingClosesAt missing in events from before it existed; it was always 12 hours */
    private record Payload(UUID sessionId, UUID activityId, Instant startAt, Instant bookingClosesAt, String status,
                           Integer capacity, Integer remaining) {
    }
}
