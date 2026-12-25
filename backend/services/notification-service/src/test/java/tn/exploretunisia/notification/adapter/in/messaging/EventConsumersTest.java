package tn.exploretunisia.notification.adapter.in.messaging;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentMatchers;
import tn.exploretunisia.notification.application.NotificationService;
import tn.exploretunisia.notification.domain.NotificationType;
import tools.jackson.databind.json.JsonMapper;

import java.util.Map;

import static java.util.UUID.fromString;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

class EventConsumersTest {

    private static final String BOOKING = "00000000-0000-0000-0000-000000000001";
    private static final String CUSTOMER = "00000000-0000-0000-0000-000000000002";
    private static final String PAYMENT = "00000000-0000-0000-0000-000000000003";

    private final NotificationService notifications = mock(NotificationService.class);
    private final EventReader reader = new EventReader(JsonMapper.builder().build());

    @Test
    void confirmedBookingNotifiesTheCustomer() {
        new BookingEventConsumer(notifications, reader).onBookingConfirmed(event("""
                {"bookingId":"%s","customerId":"%s","totalAmount":"90.000","currency":"TND","status":"CONFIRMED"}
                """.formatted(BOOKING, CUSTOMER)));

        verify(notifications).createNotification(eq(fromString(CUSTOMER)), eq(NotificationType.BOOKING_CONFIRMED),
                ArgumentMatchers.<Map<String, String>>argThat(data -> data.get("totalAmount").equals("90.000")));
    }

    @Test
    void failedPaymentNotifiesTheCustomer() {
        new PaymentEventConsumer(notifications, reader).onPaymentFailed(event("""
                {"paymentId":"%s","bookingId":"%s","customerId":"%s"}""".formatted(PAYMENT, BOOKING, CUSTOMER)));

        verify(notifications).createNotification(eq(fromString(CUSTOMER)), eq(NotificationType.PAYMENT_FAILED),
                ArgumentMatchers.anyMap());
    }

    @Test
    void anEventWithoutACustomerFailsSoItReachesTheDeadLetterTopic() {
        var consumer = new PaymentEventConsumer(notifications, reader);

        assertThatThrownBy(() -> consumer.onPaymentSucceeded(event("{\"paymentId\":\"" + PAYMENT + "\"}")));
        assertThatThrownBy(() -> consumer.onPaymentSucceeded("not json"));
        verifyNoInteractions(notifications);
    }

    private static String event(String payload) {
        return """
                {"eventId":"00000000-0000-0000-0000-0000000000ff","eventType":"t","schemaVersion":1,
                 "occurredAt":"2026-11-07T14:00:00Z","aggregateId":"a","correlationId":null,"payload":%s}
                """.formatted(payload);
    }
}
