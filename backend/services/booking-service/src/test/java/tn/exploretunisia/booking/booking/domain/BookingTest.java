package tn.exploretunisia.booking.booking.domain;

import org.junit.jupiter.api.Test;
import tn.exploretunisia.booking.schedule.domain.ActivitySchedule;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class BookingTest {

    private static final Instant NOW = Instant.parse("2026-01-01T10:00:00Z");

    private ActivitySchedule schedule(int capacity) {
        return ActivitySchedule.open(UUID.randomUUID(), UUID.randomUUID(), "Boat trip",
                NOW.plusSeconds(3600), NOW.plusSeconds(7200), capacity,
                new BigDecimal("50.00"), "TND", NOW);
    }

    private Booking hold(int participants) {
        return Booking.createHold(UUID.randomUUID(), schedule(10), participants, NOW, NOW.plusSeconds(900), null);
    }

    @Test
    void newHoldIsPendingPaymentWithSnapshotPrice() {
        Booking booking = hold(3);
        assertThat(booking.getStatus()).isEqualTo(BookingStatus.PENDING_PAYMENT);
        assertThat(booking.getTotalAmount()).isEqualByComparingTo("150.00");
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

    @Test
    void expiredHoldCannotBeConfirmed() {
        Booking booking = hold(1);
        booking.expire(NOW);
        assertThat(booking.getStatus()).isEqualTo(BookingStatus.EXPIRED);
        assertThatThrownBy(() -> booking.confirm(NOW)).isInstanceOf(BookingDomainException.class);
    }
}
