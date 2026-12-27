package tn.exploretunisia.identity.account.application;

import java.util.UUID;

/** What booking-service and payment-service still have open for a traveler. */
public interface Obligations {

    /**
     * @param refundsStarting cancelled moments ago: payment-service may not know the refund yet
     */
    record Bookings(int upcomingBookings, int waitingForPayment, int refundsStarting) {

        public boolean isEmpty() {
            return upcomingBookings == 0 && waitingForPayment == 0 && refundsStarting == 0;
        }
    }

    /** @param openPayments started, and nobody knows yet how they ended */
    record Payments(int openPayments, int openRefunds) {
    }

    Bookings bookings(UUID userId);

    /** The same answer. When nothing is open, this person cannot book for the next minutes: long enough to close the account. */
    Bookings stopBooking(UUID userId);

    Payments payments(UUID userId);

    /** One of them did not answer, or not clearly. Nothing may be closed then. */
    class UnavailableException extends RuntimeException {

        public UnavailableException(Throwable cause) {
            super("A service that must be asked first did not answer", cause);
        }
    }
}
