package tn.exploretunisia.review.review.adapter.in.messaging;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tn.exploretunisia.review.review.application.ReviewService;
import tn.exploretunisia.review.review.domain.CompletedBooking;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

class BookingEventConsumerTest {

    private final ReviewService reviews = mock(ReviewService.class);
    private final BookingEventConsumer consumer = new BookingEventConsumer(reviews, JsonMapper.builder().build());
    private final UUID booking = UUID.randomUUID();
    private final UUID activity = UUID.randomUUID();
    private final UUID provider = UUID.randomUUID();
    private final UUID customer = UUID.randomUUID();

    @Test
    void aCompletedBookingCanBeReviewed() {
        consumer.onBookingChanged(event("booking.completed.v1"));
        verify(reviews).onBookingCompleted(any(), eq(new CompletedBooking(booking, activity, provider, customer, "Kayak",
                Instant.parse("2026-11-07T10:00:00Z"), Instant.parse("2026-11-07T12:00:00Z"))));
    }

    @ParameterizedTest
    @ValueSource(strings = {"booking.created.v1", "booking.confirmed.v1", "booking.cancelled.v1", "booking.no-show.v1"})
    void noOtherBookingCan(String type) {
        consumer.onBookingChanged(event(type));
        verifyNoInteractions(reviews);
    }

    @Test
    void anIncompleteEventFails() {
        for (String field : List.of("eventId", "customerId", "providerId", "endAt")) {
            assertThatThrownBy(() -> consumer.onBookingChanged(event("booking.completed.v1").replace(field, "other")))
                    .as(field).isInstanceOf(IllegalArgumentException.class);
        }
        verifyNoInteractions(reviews);
    }

    private String event(String type) {
        return """
                {"eventId": "%s", "eventType": "%s", "schemaVersion": 1, "occurredAt": "2026-11-07T14:00:00Z",
                 "aggregateId": "%s", "payload": {"bookingId": "%s", "activityId": "%s", "customerId": "%s", "providerId": "%s",
                 "activityTitle": "Kayak", "startAt": "2026-11-07T10:00:00Z", "endAt": "2026-11-07T12:00:00Z"}}"""
                .formatted(UUID.randomUUID(), type, booking, booking, activity, customer, provider);
    }
}
