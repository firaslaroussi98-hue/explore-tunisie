package tn.exploretunisia.notification.domain;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.Instant;
import java.util.UUID;

/**
 * The facts of a message. Never the name or phone of a traveler, nor the words of staff: those are read after signing in.
 *
 * @param amount      in minor units: what was paid, or what comes back; empty for a booking that was never paid
 * @param cancelledBy TRAVELER, PROVIDER or SUPPORT
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record NotificationDetails(UUID bookingId, UUID scheduleId, UUID activityId, String activityTitle, Instant startAt,
                                  Integer participants, Long amount, String currency, String cancelledBy) {

    public static NotificationDetails none() {
        return new NotificationDetails(null, null, null, null, null, null, null, null, null);
    }

    public static NotificationDetails ofActivity(UUID activityId, String title) {
        return new NotificationDetails(null, null, activityId, title, null, null, null, null, null);
    }

    public static NotificationDetails ofBooking(BookingCopy booking) {
        return new NotificationDetails(booking.bookingId(), booking.scheduleId(), null, booking.activityTitle(),
                booking.startAt(), booking.participants(), null, null, null);
    }

    public static NotificationDetails ofUnknownBooking(UUID bookingId) {
        return new NotificationDetails(bookingId, null, null, null, null, null, null, null, null);
    }

    public NotificationDetails withAmount(Long minorUnits, String currency) {
        return new NotificationDetails(bookingId, scheduleId, activityId, activityTitle, startAt, participants, minorUnits,
                minorUnits == null ? null : currency, cancelledBy);
    }

    public NotificationDetails withCancelledBy(String who) {
        return new NotificationDetails(bookingId, scheduleId, activityId, activityTitle, startAt, participants, amount,
                currency, who);
    }
}
