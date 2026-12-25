package tn.exploretunisia.notification.domain;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class NotificationTest {

    private static final Instant NOW = Instant.parse("2026-11-07T14:00:00Z");
    private static final Instant LATER = NOW.plusSeconds(300);

    @Test
    void startsPending() {
        Notification notification = email();

        assertThat(notification.getStatus()).isEqualTo(NotificationStatus.PENDING);
        assertThat(notification.getRetryCount()).isZero();
        assertThat(notification.isPending()).isTrue();
    }

    @Test
    void sendingTwiceKeepsTheFirstDate() {
        Notification notification = email();

        notification.markSent(NOW);
        notification.markSent(LATER);

        assertThat(notification.getStatus()).isEqualTo(NotificationStatus.SENT);
        assertThat(notification.getSentAt()).isEqualTo(NOW);
    }

    @Test
    void aFailureWithARetryDateStaysPendingAndWithoutOneIsFinal() {
        Notification notification = email();

        notification.markFailed("SMTP down", LATER, NOW);
        assertThat(notification.getStatus()).isEqualTo(NotificationStatus.RETRYING);
        assertThat(notification.isPending()).isTrue();

        notification.markFailed("SMTP down", null, LATER);
        assertThat(notification.getStatus()).isEqualTo(NotificationStatus.FAILED);
        assertThat(notification.isPending()).isFalse();
        assertThat(notification.getRetryCount()).isEqualTo(2);
    }

    @Test
    void requiresSubjectAndBody() {
        assertThatThrownBy(() -> Notification.create(UUID.randomUUID(), NotificationType.BOOKING_CONFIRMED,
                NotificationChannel.EMAIL, " ", "Body", NOW)).isInstanceOf(NotificationDomainException.class);
        assertThatThrownBy(() -> Notification.create(UUID.randomUUID(), NotificationType.BOOKING_CONFIRMED,
                NotificationChannel.EMAIL, "Subject", null, NOW)).isInstanceOf(NotificationDomainException.class);
    }

    private static Notification email() {
        return Notification.create(UUID.randomUUID(), NotificationType.BOOKING_CONFIRMED, NotificationChannel.EMAIL,
                "Subject", "Body", NOW);
    }
}
