package tn.exploretunisia.review.review.adapter.in.messaging;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tn.exploretunisia.review.review.application.ReviewService;
import tools.jackson.databind.json.JsonMapper;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

class BookingEventConsumerTest {

    private final ReviewService reviews = mock(ReviewService.class);
    private final BookingEventConsumer consumer = new BookingEventConsumer(reviews, JsonMapper.builder().build());
    private final UUID booking = UUID.randomUUID();
    private final UUID activity = UUID.randomUUID();
    private final UUID customer = UUID.randomUUID();

    @Test
    void aCompletedBookingCanBeReviewed() {
        consumer.onBookingChanged(event("booking.completed.v1"));
        verify(reviews).onBookingCompleted(booking, activity, customer);
    }

    @ParameterizedTest
    @ValueSource(strings = {"booking.created.v1", "booking.confirmed.v1", "booking.cancelled.v1", "booking.no-show.v1"})
    void noOtherBookingCan(String type) {
        consumer.onBookingChanged(event(type));
        verifyNoInteractions(reviews);
    }

    @Test
    void anIncompleteEventFails() {
        assertThatThrownBy(() -> consumer.onBookingChanged(event("booking.completed.v1").replace("customerId", "who")))
                .isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(reviews);
    }

    private String event(String type) {
        return """
                {"eventId": "%s", "eventType": "%s", "schemaVersion": 1, "occurredAt": "2026-11-07T14:00:00Z",
                 "aggregateId": "%s", "payload": {"bookingId": "%s", "activityId": "%s", "customerId": "%s"}}"""
                .formatted(UUID.randomUUID(), type, booking, booking, activity, customer);
    }
}
