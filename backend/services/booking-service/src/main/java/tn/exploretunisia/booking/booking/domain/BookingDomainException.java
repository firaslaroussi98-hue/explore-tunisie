package tn.exploretunisia.booking.booking.domain;

import tn.exploretunisia.commons.error.DomainException;

public class BookingDomainException extends DomainException {

    public BookingDomainException(String message) {
        super("BOOKING_INVALID_STATE", message);
    }

    public static BookingDomainException illegalTransition(BookingStatus from, BookingStatus to) {
        return new BookingDomainException("Illegal booking transition from %s to %s".formatted(from, to));
    }
}
