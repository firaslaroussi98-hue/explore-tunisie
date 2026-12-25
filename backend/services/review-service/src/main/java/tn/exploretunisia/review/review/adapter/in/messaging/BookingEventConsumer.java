package tn.exploretunisia.review.review.adapter.in.messaging;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tn.exploretunisia.commons.event.EventEnvelope;
import tn.exploretunisia.review.review.application.ReviewService;

import java.util.UUID;

/**
 * Consumes booking.completed events to track which bookings are eligible for review.
 */
@Component
public class BookingEventConsumer {

    private static final Logger log = LoggerFactory.getLogger(BookingEventConsumer.class);

    private final ReviewService reviewService;
    private final ObjectMapper objectMapper;

    public BookingEventConsumer(ReviewService reviewService, ObjectMapper objectMapper) {
        this.reviewService = reviewService;
        this.objectMapper = objectMapper;
    }

    @KafkaListener(topics = "booking.completed.v1", groupId = "${spring.application.name}")
    public void onBookingCompleted(String message) {
        BookingCompletedPayload payload = read(message);
        reviewService.onBookingCompleted(payload.bookingId(), payload.activityId(), payload.customerId());
        log.info("Processed booking.completed event for booking {} (activity {})",
                payload.bookingId(), payload.activityId());
    }

    private BookingCompletedPayload read(String message) {
        try {
            EventEnvelope<BookingCompletedPayload> envelope = objectMapper.readValue(message,
                    new TypeReference<EventEnvelope<BookingCompletedPayload>>() {
                    });
            BookingCompletedPayload payload = envelope.payload();
            if (payload == null || payload.bookingId() == null || payload.activityId() == null
                    || payload.customerId() == null) {
                throw new IllegalArgumentException("Booking completed event is missing required identifiers");
            }
            return payload;
        } catch (Exception e) {
            throw new IllegalArgumentException("Unreadable booking completed event", e);
        }
    }

    record BookingCompletedPayload(
            UUID bookingId,
            UUID activityId,
            UUID customerId,
            UUID providerId
    ) {
    }
}
