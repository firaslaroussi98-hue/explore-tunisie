package tn.exploretunisia.notification.domain;

import java.time.Instant;
import java.util.UUID;

/**
 * What booking-service said last about a booking.
 *
 * @param activityTitle empty for bookings from before events carried it
 * @param language      of the site when the booking was made; empty for the same bookings
 */
public record BookingCopy(UUID bookingId, long version, UUID customerId, UUID providerId, UUID scheduleId,
                          String activityTitle, String language, Instant startAt, int participants, String status) {
}
