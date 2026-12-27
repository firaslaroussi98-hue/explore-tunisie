package tn.exploretunisia.notification.domain;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/**
 * The facts of a message. Never the name or phone of a traveler, nor the words of staff: those are read after signing in.
 *
 * @param amount      in minor units: what was paid, or what comes back; empty for a booking that was never paid
 * @param cancelledBy TRAVELER, PROVIDER or SUPPORT
 * @param until       of a closed account: how long it can be restored; of a forgotten application: how long its documents stay
 * @param count       for the team: how many of the same kind
 * @param work        for the team: how many of each {@link StaffWork}
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record NotificationDetails(UUID bookingId, UUID scheduleId, UUID activityId, String activityTitle, Instant startAt,
                                  Integer participants, Long amount, String currency, String cancelledBy, Instant until, Integer count,
                                  Map<String, Integer> work) {

    public static NotificationDetails none() {
        return new NotificationDetails(null, null, null, null, null, null, null, null, null, null, null, null);
    }

    public static NotificationDetails ofCount(int count) {
        return new NotificationDetails(null, null, null, null, null, null, null, null, null, null, count, null);
    }

    public static NotificationDetails ofDeadline(Instant until) {
        return new NotificationDetails(null, null, null, null, null, null, null, null, null, until, null, null);
    }

    public static NotificationDetails ofWork(Map<String, Integer> work) {
        return new NotificationDetails(null, null, null, null, null, null, null, null, null, null, null, work);
    }

    public static NotificationDetails ofActivity(UUID activityId, String title) {
        return new NotificationDetails(null, null, activityId, title, null, null, null, null, null, null, null, null);
    }

    public static NotificationDetails ofBooking(BookingCopy booking) {
        return new NotificationDetails(booking.bookingId(), booking.scheduleId(), null, booking.activityTitle(),
                booking.startAt(), booking.participants(), null, null, null, null, null, null);
    }

    public static NotificationDetails ofUnknownBooking(UUID bookingId) {
        return new NotificationDetails(bookingId, null, null, null, null, null, null, null, null, null, null, null);
    }

    public NotificationDetails withAmount(Long minorUnits, String currency) {
        return new NotificationDetails(bookingId, scheduleId, activityId, activityTitle, startAt, participants, minorUnits,
                minorUnits == null ? null : currency, cancelledBy, until, count, work);
    }

    public NotificationDetails withCancelledBy(String who) {
        return new NotificationDetails(bookingId, scheduleId, activityId, activityTitle, startAt, participants, amount,
                currency, who, until, count, work);
    }
}
