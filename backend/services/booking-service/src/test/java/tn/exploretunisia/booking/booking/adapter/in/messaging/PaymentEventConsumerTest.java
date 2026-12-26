package tn.exploretunisia.booking.booking.adapter.in.messaging;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tn.exploretunisia.booking.booking.application.BookingService;
import tools.jackson.databind.json.JsonMapper;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;

class PaymentEventConsumerTest {

    private final BookingService bookings = mock(BookingService.class);
    private final PaymentEventConsumer consumer = new PaymentEventConsumer(bookings, JsonMapper.builder().build());
    private final UUID booking = UUID.randomUUID();
    private final UUID eventId = UUID.randomUUID();

    @Test
    void moneyConfirmsAndAFailedAttemptIsOnlyNoted() {
        consumer.onPaymentChanged(event("payment.succeeded.v1", booking.toString()));
        verify(bookings).paymentSucceeded(eq(eventId), eq(booking), any());
        consumer.onPaymentChanged(event("payment.failed.v1", booking.toString()));
        verify(bookings).paymentFailed(eq(eventId), eq(booking), any());
        verifyNoMoreInteractions(bookings);
    }

    @ParameterizedTest
    @ValueSource(strings = {"payment.expired.v1", "payment.cancelled.v1", "payment.reconciliation.required.v1", "refund.requested.v1",
            "refund.completed.v1", "refund.failed.v1"})
    void nothingElseChangesABooking(String type) {
        consumer.onPaymentChanged(event(type, booking.toString()));
        verifyNoInteractions(bookings);
    }

    @Test
    void anIncompleteEventFails() {
        assertThatThrownBy(() -> consumer.onPaymentChanged(event("payment.succeeded.v1", ""))).isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(bookings);
    }

    private String event(String type, String bookingId) {
        return """
                {"eventId": "%s", "eventType": "%s", "schemaVersion": 1, "occurredAt": "2026-12-26T10:00:00Z", "aggregateId": "p",
                 "payload": {"paymentId": "%s", "bookingId": %s, "status": "SUCCEEDED"}}"""
                .formatted(eventId, type, UUID.randomUUID(), bookingId.isEmpty() ? "null" : "\"" + bookingId + "\"");
    }
}
