package tn.exploretunisia.booking.booking.domain;

import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * Booking lifecycle. Payment status is deliberately modelled separately (in the payment
 * service); a booking can be CANCELLED while its refund is still pending.
 */
public enum BookingStatus {
    PENDING_PAYMENT,
    CONFIRMED,
    EXPIRED,
    CANCELLED,
    COMPLETED,
    NO_SHOW;

    private static final Map<BookingStatus, Set<BookingStatus>> ALLOWED = Map.of(
            PENDING_PAYMENT, EnumSet.of(CONFIRMED, EXPIRED, CANCELLED),
            CONFIRMED, EnumSet.of(CANCELLED, COMPLETED, NO_SHOW),
            // Only for a payment that arrived late, when the places could be taken again.
            EXPIRED, EnumSet.of(CONFIRMED)
    );

    public boolean canTransitionTo(BookingStatus target) {
        return ALLOWED.getOrDefault(this, Set.of()).contains(target);
    }

    /** Someone paid for it: the provider may see who comes. */
    public boolean isPaid() {
        return this == CONFIRMED || this == COMPLETED || this == NO_SHOW;
    }
}
