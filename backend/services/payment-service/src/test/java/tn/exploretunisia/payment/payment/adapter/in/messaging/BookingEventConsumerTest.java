package tn.exploretunisia.payment.payment.adapter.in.messaging;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tn.exploretunisia.payment.earnings.domain.Referral;
import tn.exploretunisia.payment.earnings.domain.Sale;
import tn.exploretunisia.payment.payment.application.PaymentService;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;

class BookingEventConsumerTest {

    private final PaymentService payments = mock(PaymentService.class);
    private final BookingEventConsumer consumer = new BookingEventConsumer(payments, JsonMapper.builder().build());
    private final UUID booking = UUID.randomUUID();
    private final UUID customer = UUID.randomUUID();
    private final UUID provider = UUID.randomUUID();
    private final UUID schedule = UUID.randomUUID();
    private final String sale = """
            , "providerId": "%s", "scheduleId": "%s", "startAt": "2026-10-24T08:00:00Z\"""".formatted(provider, schedule);

    @Test
    void aNewBookingGetsAPaymentThatEndsWithTheHold() {
        consumer.onBookingChanged(event("booking.created.v1", """
                , "customerId": "%s", "totalAmount": 120500, "currency": "TND", "holdExpiresAt": "2026-10-20T10:12:00Z\""""
                .formatted(customer)));
        verify(payments).bookingCreated(booking, customer, 120_500L, "TND", Instant.parse("2026-10-20T10:12:00Z"));
        verifyNoMoreInteractions(payments);
    }

    @Test
    void aCancelledOrLateBookingGetsItsMoneyBack() {
        consumer.onBookingChanged(event("booking.cancelled.v1", ", \"reason\": \"customer request\""));
        verify(payments).bookingCancelled(booking);
        consumer.onBookingChanged(event("booking.refund-required.v1", ", \"reason\": \"late payment\""));
        verify(payments).bookingCannotBeHonoured(booking);
        verifyNoMoreInteractions(payments);
    }

    @Test
    void aPaidBookingSaysWhatGoesBack() {
        for (long refund : new long[]{0, 50_000}) {
            consumer.onBookingChanged(event("booking.cancelled.v1", sale + ", \"refundAmount\": " + refund));
            verify(payments).paidBookingCancelled(booking, refund, new Sale(provider, schedule, Instant.parse("2026-10-24T08:00:00Z")));
        }
        assertThatThrownBy(() -> consumer.onBookingChanged(event("booking.cancelled.v1", ", \"refundAmount\": 5")))
                .as("nobody would know who earned the rest").isInstanceOf(NullPointerException.class);
        verifyNoMoreInteractions(payments);
    }

    @ParameterizedTest
    @ValueSource(strings = {"booking.completed.v1", "booking.no-show.v1"})
    void aBookingThatIsOverWasEarned(String type) {
        consumer.onBookingChanged(event(type, sale));
        verify(payments).bookingFinished(booking, new Sale(provider, schedule, Instant.parse("2026-10-24T08:00:00Z")));
    }

    @Test
    void theHotelThatBroughtItIsPassedOn() {
        UUID partner = UUID.randomUUID();
        UUID activity = UUID.randomUUID();
        String brought = ", \"partnerId\": \"" + partner + "\"";
        consumer.onBookingChanged(event("booking.completed.v1", sale + brought + ", \"activityId\": \"" + activity + "\", \"activityTitle\": \"Kayak\""));
        verify(payments).bookingFinished(booking, new Sale(provider, schedule, Instant.parse("2026-10-24T08:00:00Z"), new Referral(partner, activity, "Kayak")));
        assertThatThrownBy(() -> consumer.onBookingChanged(event("booking.completed.v1", sale + brought))).isInstanceOf(NullPointerException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {"booking.confirmed.v1", "booking.expired.v1"})
    void otherEventsChangeNothing(String type) {
        consumer.onBookingChanged(event(type, ""));
        verifyNoInteractions(payments);
    }

    @Test
    void incompleteEventsFail() {
        assertThatThrownBy(() -> consumer.onBookingChanged(event("booking.created.v1", "")))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> consumer.onBookingChanged("{\"eventType\": \"booking.cancelled.v1\", \"schemaVersion\": 1}"))
                .isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(payments);
    }

    private String event(String type, String more) {
        return """
                {"eventId": "%s", "eventType": "%s", "schemaVersion": 1, "occurredAt": "2026-10-20T10:00:00Z",
                 "aggregateId": "%s", "aggregateVersion": 1, "payload": {"bookingId": "%s"%s}}"""
                .formatted(UUID.randomUUID(), type, booking, booking, more);
    }
}
