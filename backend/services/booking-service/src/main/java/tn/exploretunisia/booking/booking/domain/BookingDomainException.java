package tn.exploretunisia.booking.booking.domain;

import tn.exploretunisia.commons.error.DomainException;

import java.util.Map;

public class BookingDomainException extends DomainException {

    private final transient Map<String, Object> facts;

    private BookingDomainException(String code, String message, Map<String, Object> facts) {
        super(code, message);
        this.facts = facts;
    }

    public static BookingDomainException idempotencyKeyReused() {
        return new BookingDomainException("IDEMPOTENCY_KEY_REUSED",
                "This Idempotency-Key was already used for a different booking request", Map.of());
    }

    public static BookingDomainException illegalTransition(BookingStatus from, BookingStatus to) {
        return new BookingDomainException("BOOKING_INVALID_STATE",
                "Illegal booking transition from %s to %s".formatted(from, to), Map.of());
    }

    public static BookingDomainException priceChanged(long total, String currency) {
        return new BookingDomainException("PRICE_CHANGED", "The price is no longer the one the traveler saw",
                Map.of("totalAmount", total, "totalCurrency", currency));
    }

    /** It decides what comes back after a cancellation, so nobody agrees to it unseen. */
    public static BookingDomainException policyChanged() {
        return new BookingDomainException("POLICY_CHANGED", "The cancellation policy is no longer the one the traveler saw",
                Map.of());
    }

    public static BookingDomainException closed() {
        return new BookingDomainException("SESSION_CLOSED", "This session takes no more bookings", Map.of());
    }

    public static BookingDomainException soldOut(int remaining) {
        return new BookingDomainException("SCHEDULE_SOLD_OUT", "Not enough free places",
                Map.of("remainingCapacity", remaining));
    }

    /** One person must not block the places of everybody else without paying. */
    public static BookingDomainException tooManyHolds() {
        return new BookingDomainException("TOO_MANY_UNPAID_BOOKINGS", "Pay or cancel an unpaid booking first", Map.of());
    }

    public static BookingDomainException notEnded() {
        return new BookingDomainException("SESSION_NOT_ENDED", "The activity has not ended yet", Map.of());
    }

    /** The refund rules come in milestone 7. Until then a paid booking is not cancelled with a wrong refund. */
    public static BookingDomainException paidCancellationUnavailable() {
        return new BookingDomainException("CANCELLATION_NOT_AVAILABLE", "A paid booking cannot be cancelled online yet",
                Map.of());
    }

    @Override
    public Map<String, Object> facts() {
        return facts;
    }
}
