package tn.exploretunisia.notification.adapter.in.messaging;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tn.exploretunisia.notification.application.NotificationService;
import tn.exploretunisia.notification.domain.NotificationChannel;
import tn.exploretunisia.notification.domain.NotificationType;

import java.time.Instant;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class PaymentEventConsumerTest {

    @Mock
    private NotificationService notificationService;

    @InjectMocks
    private PaymentEventConsumer consumer;

    @Test
    void shouldSendNotificationOnPaymentSucceeded() {
        var payload = """
            {
                "eventId": "evt-200",
                "eventType": "payment.succeeded.v1",
                "timestamp": "2026-11-07T14:00:00Z",
                "paymentIntentId": "pi-123",
                "bookingId": "booking-123",
                "userId": "user-789",
                "amount": 10000,
                "currency": "USD"
            }
            """;

        consumer.handlePaymentSucceeded(payload, "evt-200", Instant.parse("2026-11-07T14:00:00Z"));

        verify(notificationService).sendNotification(
            eq("user-789"),
            eq(NotificationType.PAYMENT_SUCCEEDED),
            eq(NotificationChannel.EMAIL),
            anyString(),
            anyString()
        );
    }

    @Test
    void shouldSendNotificationOnPaymentFailed() {
        var payload = """
            {
                "eventId": "evt-201",
                "eventType": "payment.failed.v1",
                "timestamp": "2026-11-07T14:00:00Z",
                "paymentIntentId": "pi-123",
                "bookingId": "booking-123",
                "userId": "user-789",
                "reason": "Insufficient funds"
            }
            """;

        consumer.handlePaymentFailed(payload, "evt-201", Instant.parse("2026-11-07T14:00:00Z"));

        verify(notificationService).sendNotification(
            eq("user-789"),
            eq(NotificationType.PAYMENT_FAILED),
            eq(NotificationChannel.EMAIL),
            anyString(),
            anyString()
        );
    }
}
