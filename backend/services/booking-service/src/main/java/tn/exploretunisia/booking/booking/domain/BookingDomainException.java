package tn.exploretunisia.booking.booking.domain;

import tn.exploretunisia.commons.error.DomainException;

public class BookingDomainException extends DomainException {

    public BookingDomainException(String message) {
        super("BOOKING_INVALID_STATE", message);
    }

    private BookingDomainException(String code, String message) {
        super(code, message);
    }

    public static BookingDomainException idempotencyKeyReused() {
        return new BookingDomainException("IDEMPOTENCY_KEY_REUSED",
                "This Idempotency-Key was already used for a different booking request");
    }

    public static BookingDomainException illegalTransition(BookingStatus from, BookingStatus to) {
        return new BookingDomainException("Illegal booking transition from %s to %s".formatted(from, to));
    }
}
