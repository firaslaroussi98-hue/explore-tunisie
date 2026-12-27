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

    /** Bookings of a provider that are not over, or changed so recently that their money may not be written down yet. */
    int openSales(UUID providerId);

    /** The same answer. When it is 0, nobody can book with this provider for the next minutes. */
    int stopSelling(UUID providerId);

    /** What the site owes the provider, in minor units; below 0 it is the other way round. */
    long owedTo(UUID providerId);

    /** One of them did not answer, or not clearly. Nothing may be closed then. */
    class UnavailableException extends RuntimeException {

        public UnavailableException(Throwable cause) {
            super("A service that must be asked first did not answer", cause);
        }
    }
}
