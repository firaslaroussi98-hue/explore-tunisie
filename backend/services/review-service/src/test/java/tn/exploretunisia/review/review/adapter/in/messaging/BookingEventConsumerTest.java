package tn.exploretunisia.review.review.adapter.in.messaging;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tn.exploretunisia.commons.event.EventEnvelope;
import tn.exploretunisia.review.review.application.ReviewService;

import java.time.Instant;
import java.util.UUID;

import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BookingEventConsumerTest {

    @Mock
    private ReviewService reviewService;

    private final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());

    private BookingEventConsumer consumer;

    @BeforeEach
    void setUp() {
        consumer = new BookingEventConsumer(reviewService, objectMapper);
    }

    @Test
    void shouldCallOnBookingCompletedWithCorrectPayload() throws Exception {
        var bookingId = UUID.randomUUID();
        var activityId = UUID.randomUUID();
        var customerId = UUID.randomUUID();
        var providerId = UUID.randomUUID();
        var eventId = UUID.randomUUID();

        var payload = new BookingEventConsumer.BookingCompletedPayload(bookingId, activityId, customerId, providerId);
        var envelope = EventEnvelope.of("booking.completed.v1", 1, bookingId.toString(), "corr-123", payload);
        // Manually set eventId and occurredAt for test determinism
        envelope = new EventEnvelope<>(eventId, "booking.completed.v1", 1, Instant.parse("2026-11-07T14:00:00Z"),
                bookingId.toString(), "corr-123", payload);

        var message = objectMapper.writeValueAsString(envelope);

        consumer.onBookingCompleted(message);

        verify(reviewService).onBookingCompleted(bookingId, activityId, customerId);
    }

    @Test
    void shouldHandleIdempotentProcessing() throws Exception {
        var bookingId = UUID.randomUUID();
        var activityId = UUID.randomUUID();
        var customerId = UUID.randomUUID();
        var providerId = UUID.randomUUID();
        var eventId = UUID.randomUUID();

        var payload = new BookingEventConsumer.BookingCompletedPayload(bookingId, activityId, customerId, providerId);
        var envelope = new EventEnvelope<>(eventId, "booking.completed.v1", 1, Instant.parse("2026-11-07T14:00:00Z"),
                bookingId.toString(), "corr-123", payload);

        var message = objectMapper.writeValueAsString(envelope);

        // Process the same event twice - should not throw
        consumer.onBookingCompleted(message);
        consumer.onBookingCompleted(message);

        // Service is called twice (idempotency handled at service level)
        verify(reviewService, times(2)).onBookingCompleted(bookingId, activityId, customerId);
    }
}