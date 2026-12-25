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
    PAYMENT_FAILED,
    EXPIRED,
    CANCELLED,
    COMPLETED;

    private static final Map<BookingStatus, Set<BookingStatus>> ALLOWED = Map.of(
            PENDING_PAYMENT, EnumSet.of(CONFIRMED, PAYMENT_FAILED, EXPIRED, CANCELLED),
            CONFIRMED, EnumSet.of(CANCELLED, COMPLETED),
            PAYMENT_FAILED, EnumSet.noneOf(BookingStatus.class),
            EXPIRED, EnumSet.noneOf(BookingStatus.class),
            CANCELLED, EnumSet.noneOf(BookingStatus.class),
            COMPLETED, EnumSet.noneOf(BookingStatus.class)
    );

    public boolean canTransitionTo(BookingStatus target) {
        return ALLOWED.getOrDefault(this, Set.of()).contains(target);
    }

    /** Capacity stays consumed for these states. */
    public boolean holdsCapacity() {
        return this == PENDING_PAYMENT || this == CONFIRMED || this == COMPLETED;
    }

    public boolean isTerminal() {
        return this == PAYMENT_FAILED || this == EXPIRED || this == CANCELLED || this == COMPLETED;
    }
}
