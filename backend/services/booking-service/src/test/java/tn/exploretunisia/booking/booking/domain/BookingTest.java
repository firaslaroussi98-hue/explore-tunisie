package tn.exploretunisia.booking.booking.domain;

import org.junit.jupiter.api.Test;
import tn.exploretunisia.booking.activity.domain.ActivityCopy;
import tn.exploretunisia.booking.schedule.domain.ActivitySchedule;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class BookingTest {

    private static final Instant NOW = Instant.parse("2026-01-01T10:00:00Z");

    private final ActivityCopy activity = new ActivityCopy(UUID.randomUUID(), UUID.randomUUID(), "PUBLISHED", "Boat trip",
            120, 1, 10, 50_000, "TND", "FLEXIBLE", false, 0, null, null);

    private Booking hold(int adults) {
        ActivitySchedule session = ActivitySchedule.open(activity, NOW.plusSeconds(7200), NOW.plusSeconds(3600), 10, null, NOW);
        return Booking.createHold(UUID.randomUUID(), session, activity, CancellationTerms.parse("24h:100"), new Travelers("Amel", "20000000", adults, 0), "ar", NOW,
                NOW.plusSeconds(900), "key");
    }

    @Test
    void newHoldIsPendingPaymentWithSnapshotPrice() {
        Booking booking = hold(3);
        assertThat(booking.getStatus()).isEqualTo(BookingStatus.PENDING_PAYMENT);
        assertThat(booking.getTotalAmount()).isEqualTo(150_000L);
        assertThat(booking.getTotalCurrency()).isEqualTo("TND");
        assertThat(booking.getHoldExpiresAt()).isEqualTo(NOW.plusSeconds(900));
    }

    @Test
    void confirmClearsHold() {
        Booking booking = hold(1);
        booking.confirm(NOW);
        assertThat(booking.getStatus()).isEqualTo(BookingStatus.CONFIRMED);
        assertThat(booking.getHoldExpiresAt()).isNull();
    }

    @Test
    void cannotCompleteBeforeConfirmation() {
        Booking booking = hold(1);
        assertThatThrownBy(() -> booking.complete(NOW)).isInstanceOf(BookingDomainException.class);
    }

    @Test
    void cancelledBookingCannotBeConfirmed() {
        Booking booking = hold(1);
        booking.cancel(NOW);
        assertThat(booking.getStatus()).isEqualTo(BookingStatus.CANCELLED);
        assertThatThrownBy(() -> booking.confirm(NOW)).isInstanceOf(BookingDomainException.class);
    }

    @Test
    void confirmIsIdempotent() {
        Booking booking = hold(1);
        booking.confirm(NOW);
        booking.confirm(NOW);
        assertThat(booking.getStatus()).isEqualTo(BookingStatus.CONFIRMED);
    }

    /** Only for a late payment; the service first takes the places again. */
    @Test
    void anExpiredHoldCanStillBeConfirmedButNotCompleted() {
        Booking booking = hold(1);
        booking.expire(NOW);
        assertThatThrownBy(() -> booking.complete(NOW)).isInstanceOf(BookingDomainException.class);
        booking.confirm(NOW);
        assertThat(booking.getStatus()).isEqualTo(BookingStatus.CONFIRMED);
    }

    @Test
    void theNameAndPhoneStayOutOfLogs() {
        assertThat(hold(1).getTravelers().toString()).doesNotContain("Amel").doesNotContain("2000");
    }
}
