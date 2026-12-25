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
class BookingEventConsumerTest {

    @Mock
    private NotificationService notificationService;

    @Mock
    private BookingDataCache bookingDataCache;

    @InjectMocks
    private BookingEventConsumer consumer;

    @Test
    void shouldSendNotificationOnBookingConfirmed() {
        var payload = """
            {
                "eventId": "evt-123",
                "eventType": "booking.confirmed.v1",
                "timestamp": "2026-11-07T14:00:00Z",
                "bookingId": "booking-123",
                "userId": "user-789",
                "activityId": "activity-456"
            }
            """;

        consumer.handleBookingConfirmed(payload, "evt-123", Instant.parse("2026-11-07T14:00:00Z"));

        verify(notificationService).sendBookingConfirmation(eq("user-789"), anyString());
    }

    @Test
    void shouldSendNotificationOnBookingCompleted() {
        var payload = """
            {
                "eventId": "evt-124",
                "eventType": "booking.completed.v1",
                "timestamp": "2026-11-07T14:00:00Z",
                "bookingId": "booking-123",
                "userId": "user-789"
            }
            """;

        consumer.handleBookingCompleted(payload, "evt-124", Instant.parse("2026-11-07T14:00:00Z"));

        verify(notificationService).sendNotification(
            eq("user-789"),
            eq(NotificationType.BOOKING_COMPLETED),
            eq(NotificationChannel.EMAIL),
            anyString(),
            anyString()
        );
    }

    @Test
    void shouldSendNotificationOnBookingCancelled() {
        var payload = """
            {
                "eventId": "evt-125",
                "eventType": "booking.cancelled.v1",
                "timestamp": "2026-11-07T14:00:00Z",
                "bookingId": "booking-123",
                "userId": "user-789",
                "reason": "Customer request"
            }
            """;

        consumer.handleBookingCancelled(payload, "evt-125", Instant.parse("2026-11-07T14:00:00Z"));

        verify(notificationService).sendNotification(
            eq("user-789"),
            eq(NotificationType.BOOKING_CANCELLED),
            eq(NotificationChannel.EMAIL),
            anyString(),
            anyString()
        );
    }
}
