package tn.exploretunisia.notification.domain;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class NotificationTest {

    private static final Instant NOW = Instant.parse("2026-11-07T14:00:00Z");
    private static final Instant TOO_LATE = NOW.plus(Duration.ofHours(48));

    @Test
    void aMessageOnTheSiteIsDeliveredOnceStored() {
        Notification message = Notification.inApp(UUID.randomUUID(), NotificationType.BOOKING_CONFIRMED,
                NotificationDetails.none(), NOW);
        assertThat(message.getStatus()).isEqualTo(NotificationStatus.SENT);
        assertThat(message.getAudience()).isEqualTo(Audience.TRAVELER);
    }

    @Test
    void sendingTwiceKeepsTheFirstDate() {
        Notification email = email();
        email.claim(Duration.ofMinutes(5), NOW);
        email.markSent("S", "B", NOW);
        email.markSent("S", "B", NOW.plusSeconds(300));

        assertThat(email.getStatus()).isEqualTo(NotificationStatus.SENT);
        assertThat(email.getSentAt()).isEqualTo(NOW);
    }

    /** A mail server that is down for a whole day loses nothing. */
    @Test
    void waitsLongerAndLongerAndGivesUpOnlyWhenItIsOldNews() {
        Notification email = email();
        Instant now = NOW;
        int attempts = 0;
        while (email.isPending()) {
            email.claim(Duration.ofMinutes(5), now);
            email.retryLater("down", now);
            attempts++;
            if (attempts == 1) {
                assertThat(email.getNextRetryAt()).isEqualTo(NOW.plus(Duration.ofMinutes(1)));
            }
            if (email.isPending()) {
                assertThat(Duration.between(now, email.getNextRetryAt())).isLessThanOrEqualTo(Duration.ofHours(1));
                now = email.getNextRetryAt();
            }
        }
        assertThat(email.getStatus()).isEqualTo(NotificationStatus.FAILED);
        assertThat(now).isBetween(TOO_LATE.minus(Duration.ofHours(1)), TOO_LATE);
        assertThat(attempts).isBetween(48, 60);
    }

    @Test
    void whatIsSentOrSkippedStaysSo() {
        Notification skipped = email();
        skipped.skip("off", NOW);
        assertThatThrownBy(() -> skipped.claim(Duration.ofMinutes(5), NOW)).isInstanceOf(NotificationDomainException.class);
        assertThat(skipped.getStatus()).isEqualTo(NotificationStatus.SKIPPED);
        assertThat(skipped.getSentAt()).isNull();
    }

    @Test
    void aFailedEmailIsSentAgainUnlessItsOutingHasStarted() {
        Notification email = email();
        assertThatThrownBy(() -> email.sendAgain(Duration.ofHours(48), NOW)).as("still waiting").isInstanceOf(NotificationDomainException.class);
        email.giveUp("no address", NOW);
        Instant later = NOW.plus(Duration.ofDays(10));
        email.sendAgain(Duration.ofHours(48), later);
        assertThat(email.isPending()).isTrue();
        assertThat(email.getSendUntil()).isEqualTo(later.plus(Duration.ofHours(48)));

        Instant start = NOW.plus(Duration.ofHours(20));
        for (NotificationType type : List.of(NotificationType.BOOKING_REMINDER, NotificationType.BOOKING_CONFIRMED,
                NotificationType.PROVIDER_BOOKING_CONFIRMED)) {
            Notification announcement = Notification.email(UUID.randomUUID(), type, "fr",
                    new NotificationDetails(UUID.randomUUID(), null, null, "Kayak", start, 2, null, null, null, null, null, null), start, NOW);
            announcement.giveUp("no address", NOW);
            assertThatThrownBy(() -> announcement.sendAgain(Duration.ofHours(48), start)).isInstanceOf(NotificationDomainException.class);
            announcement.sendAgain(Duration.ofHours(48), start.minusSeconds(60));
            assertThat(announcement.getSendUntil()).isEqualTo(start);
        }
    }

    private static Notification email() {
        return Notification.email(UUID.randomUUID(), NotificationType.BOOKING_CONFIRMED, "fr", NotificationDetails.none(),
                TOO_LATE, NOW);
    }
}
