package tn.exploretunisia.review.review.adapter.in.messaging;

import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tn.exploretunisia.commons.event.EventEnvelope;
import tn.exploretunisia.review.review.application.ReviewService;
import tn.exploretunisia.review.review.domain.CompletedBooking;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.util.UUID;

/** Only a completed booking can be reviewed; the other events of a booking do not matter here. */
@Component
public class BookingEventConsumer {

    private final ReviewService reviews;
    private final JsonMapper json;

    public BookingEventConsumer(ReviewService reviews, JsonMapper json) {
        this.reviews = reviews;
        this.json = json;
    }

    /** An unreadable event fails, so it ends in the list of failed events instead of being lost. */
    @KafkaListener(topics = "booking.booking.v1")
    public void onBookingChanged(String message) {
        EventEnvelope<Booking> event = json.readValue(message, new TypeReference<>() {
        });
        Booking booking = event.payload();
        if (event.eventId() == null || event.eventType() == null || booking == null || booking.bookingId() == null
                || booking.activityId() == null || booking.providerId() == null || booking.customerId() == null) {
            throw new IllegalArgumentException("Incomplete booking event " + event.eventId());
        }
        if (event.eventType().equals("booking.completed.v1")) {
            if (booking.startAt() == null || booking.endAt() == null) {
                throw new IllegalArgumentException("Incomplete booking event " + event.eventId());
            }
            reviews.onBookingCompleted(event.eventId(), new CompletedBooking(booking.bookingId(), booking.activityId(),
                    booking.providerId(), booking.customerId(), booking.activityTitle(), booking.startAt(), booking.endAt()));
        }
    }

    private record Booking(UUID bookingId, UUID activityId, UUID providerId, UUID customerId, String activityTitle,
                           Instant startAt, Instant endAt) {
    }
}
