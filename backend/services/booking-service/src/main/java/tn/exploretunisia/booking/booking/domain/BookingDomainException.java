package tn.exploretunisia.booking.booking.domain;

import tn.exploretunisia.commons.error.DomainException;

import java.time.Instant;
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

    /** The provider no longer fetches people there, or at another time. */
    public static BookingDomainException pickupChanged() {
        return new BookingDomainException("PICKUP_CHANGED", "The pickup is no longer the one the traveler saw", Map.of());
    }

    /** From then on the provider plans the tour. */
    public static BookingDomainException pickupClosed() {
        return new BookingDomainException("PICKUP_CLOSED", "The pickup can no longer be changed", Map.of());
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

    /** Three times in a day this person held places and did not pay. */
    public static BookingDomainException paused(Instant until) {
        return new BookingDomainException("BOOKING_PAUSED", "Too many bookings were not paid", Map.of("availableAt", until.toString()));
    }

    /** The person closed the account, or is doing it at this moment. */
    public static BookingDomainException accountClosed() {
        return new BookingDomainException("ACCOUNT_CLOSED", "This account is being closed", Map.of());
    }

    public static BookingDomainException notEnded() {
        return new BookingDomainException("SESSION_NOT_ENDED", "The activity has not ended yet", Map.of());
    }

    /** What comes back depends on the time, so nobody cancels with another amount than the one they saw. */
    public static BookingDomainException refundChanged(long refund, String currency) {
        return new BookingDomainException("REFUND_CHANGED", "The refund is not the one that was shown",
                Map.of("refundAmount", refund, "refundCurrency", currency));
    }

    public static BookingDomainException tooLateToCancel() {
        return new BookingDomainException("CANCELLATION_TOO_LATE", "The activity has already started", Map.of());
    }

    /** Staff also travel and offer activities; somebody else decides about their money. */
    public static BookingDomainException own() {
        return new BookingDomainException("OWN_BOOKING", "Another member of the team must decide about this booking", Map.of());
    }

    @Override
    public Map<String, Object> facts() {
        return facts;
    }
}
