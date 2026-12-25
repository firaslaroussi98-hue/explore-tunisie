package tn.exploretunisia.payment.payment.adapter.in.messaging;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tn.exploretunisia.payment.payment.application.PaymentService;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

class BookingEventConsumerTest {

    private final PaymentService payments = mock(PaymentService.class);
    private final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());
    private final BookingEventConsumer consumer = new BookingEventConsumer(payments, objectMapper);

    @Test
    void createsPaymentFromBookingCreatedEvent() {
        UUID bookingId = UUID.randomUUID();
        UUID customerId = UUID.randomUUID();
        String message = """
                {
                  "eventId": "%s",
                  "eventType": "booking.created.v1",
                  "schemaVersion": 1,
                  "occurredAt": "2026-10-20T10:00:00Z",
                  "aggregateId": "%s",
                  "correlationId": "corr-1",
                  "payload": {
                    "bookingId": "%s",
                    "customerId": "%s",
                    "totalAmount": 120.50,
                    "currency": "TND",
                    "holdExpiresAt": "2026-10-20T10:12:00Z"
                  }
                }
                """.formatted(UUID.randomUUID(), bookingId, bookingId, customerId);

        consumer.onBookingCreated(message);

        ArgumentCaptor<BigDecimal> amount = ArgumentCaptor.forClass(BigDecimal.class);
        ArgumentCaptor<Instant> expiresAt = ArgumentCaptor.forClass(Instant.class);
        verify(payments).onBookingCreated(eq(bookingId), eq(customerId), amount.capture(), eq("TND"),
                expiresAt.capture());
        assertThat(amount.getValue()).isEqualByComparingTo("120.50");
        assertThat(expiresAt.getValue()).isEqualTo(Instant.parse("2026-10-20T10:12:00Z"));
    }

    @Test
    void handlesBookingCancelledEvent() {
        UUID bookingId = UUID.randomUUID();
        String message = """
                {
                  "eventId": "%s",
                  "eventType": "booking.cancelled.v1",
                  "schemaVersion": 1,
                  "occurredAt": "2026-10-20T10:00:00Z",
                  "aggregateId": "%s",
                  "payload": { "bookingId": "%s", "reason": "customer request" }
                }
                """.formatted(UUID.randomUUID(), bookingId, bookingId);

        consumer.onBookingCancelled(message);

        verify(payments).onBookingCancelled(bookingId, "customer request");
    }

    @Test
    void requestsRefundWhenLatePaymentCannotBeHonoured() {
        UUID bookingId = UUID.randomUUID();
        String message = """
                {
                  "eventId": "%s",
                  "eventType": "booking.refund-required.v1",
                  "schemaVersion": 1,
                  "occurredAt": "2026-10-20T10:00:00Z",
                  "aggregateId": "%s",
                  "payload": {
                    "bookingId": "%s",
                    "reason": "late verified payment for EXPIRED booking"
                  }
                }
                """.formatted(UUID.randomUUID(), bookingId, bookingId);

        consumer.onBookingRefundRequired(message);

        verify(payments).onBookingRefundRequired(bookingId, "late verified payment for EXPIRED booking");
    }

    @Test
    void rejectsEventsMissingRequiredFields() {
        String message = """
                {
                  "eventId": "%s",
                  "eventType": "booking.created.v1",
                  "schemaVersion": 1,
                  "payload": { "bookingId": "%s" }
                }
                """.formatted(UUID.randomUUID(), UUID.randomUUID());

        org.assertj.core.api.Assertions.assertThatThrownBy(() -> consumer.onBookingCreated(message))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("missing required");
        verifyNoInteractions(payments);
    }
}
