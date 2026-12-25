package tn.exploretunisia.notification.domain;

import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class NotificationTest {

    @Test
    void shouldCreateNotificationWithValidData() {
        var notification = new Notification(
            null,
            "user-123",
            NotificationType.BOOKING_CONFIRMED,
            NotificationChannel.EMAIL,
            "user@example.com",
            "Booking Confirmed",
            "Your booking has been confirmed.",
            NotificationStatus.PENDING,
            null,
            0,
            Instant.now()
        );

        assertThat(notification.userId()).isEqualTo("user-123");
        assertThat(notification.type()).isEqualTo(NotificationType.BOOKING_CONFIRMED);
        assertThat(notification.status()).isEqualTo(NotificationStatus.PENDING);
        assertThat(notification.retryCount()).isZero();
    }

    @Test
    void shouldMarkAsSent() {
        var notification = new Notification(
            "notif-1",
            "user-123",
            NotificationType.BOOKING_CONFIRMED,
            NotificationChannel.EMAIL,
            "user@example.com",
            "Subject",
            "Body",
            NotificationStatus.PENDING,
            null,
            0,
            Instant.now()
        );

        var sent = notification.markAsSent();

        assertThat(sent.status()).isEqualTo(NotificationStatus.SENT);
        assertThat(sent.sentAt()).isNotNull();
    }

    @Test
    void shouldMarkAsFailed() {
        var notification = new Notification(
            "notif-1",
            "user-123",
            NotificationType.BOOKING_CONFIRMED,
            NotificationChannel.EMAIL,
            "user@example.com",
            "Subject",
            "Body",
            NotificationStatus.PENDING,
            null,
            0,
            Instant.now()
        );

        var failed = notification.markAsFailed("SMTP connection failed");

        assertThat(failed.status()).isEqualTo(NotificationStatus.FAILED);
        assertThat(failed.retryCount()).isEqualTo(1);
    }

    @Test
    void shouldTrackMultipleRetries() {
        var notification = new Notification(
            "notif-1",
            "user-123",
            NotificationType.BOOKING_CONFIRMED,
            NotificationChannel.EMAIL,
            "user@example.com",
            "Subject",
            "Body",
            NotificationStatus.PENDING,
            null,
            0,
            Instant.now()
        );

        var failed1 = notification.markAsFailed("Error 1");
        var failed2 = failed1.markAsFailed("Error 2");
        var failed3 = failed2.markAsFailed("Error 3");

        assertThat(failed3.retryCount()).isEqualTo(3);
    }

    @Test
    void shouldNotMarkAlreadySentNotificationAsFailed() {
        var notification = new Notification(
            "notif-1",
            "user-123",
            NotificationType.BOOKING_CONFIRMED,
            NotificationChannel.EMAIL,
            "user@example.com",
            "Subject",
            "Body",
            NotificationStatus.SENT,
            Instant.now(),
            0,
            Instant.now()
        );

        assertThatThrownBy(() -> notification.markAsFailed("Error"))
            .isInstanceOf(NotificationDomainException.class)
            .hasMessageContaining("already been sent");
    }

    @Test
    void shouldRequireRecipient() {
        assertThatThrownBy(() -> new Notification(
            null,
            "user-123",
            NotificationType.BOOKING_CONFIRMED,
            NotificationChannel.EMAIL,
            null, // Invalid: null recipient
            "Subject",
            "Body",
            NotificationStatus.PENDING,
            null,
            0,
            Instant.now()
        ))
            .isInstanceOf(NotificationDomainException.class)
            .hasMessageContaining("Recipient cannot be null");
    }
}
