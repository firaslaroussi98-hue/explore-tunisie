package tn.exploretunisia.review.review.domain;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

/**
 * What booking-service said about an outing that took place: only this can be reviewed.
 *
 * @param endAt empty for bookings completed before it was copied; nobody knows when their time ends, so it has
 */
public record CompletedBooking(UUID bookingId, UUID activityId, UUID providerId, UUID customerId, String activityTitle,
                               Instant startAt, Instant endAt) {

    /** The last moment for a review; empty when there is none. */
    public Instant reviewUntil(Duration openFor) {
        return endAt == null ? null : endAt.plus(openFor);
    }

    public boolean isOpen(Duration openFor, Instant now) {
        return endAt != null && !now.isAfter(endAt.plus(openFor));
    }
}
