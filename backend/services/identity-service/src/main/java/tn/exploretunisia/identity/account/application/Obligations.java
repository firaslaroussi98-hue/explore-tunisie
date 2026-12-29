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

    /**
     * @param open   not over, or changed so recently that their money may not be written down yet
     * @param earned over, and the traveler did not get everything back
     */
    record Sales(int open, int earned) {
    }

    /**
     * @param balance what the site owes the provider, in minor units; below 0 it is the other way round
     * @param settled how many bookings are in it. Fewer than were earned: the balance is not the last word yet
     */
    record Account(long balance, int settled) {
    }

    Bookings bookings(UUID userId);

    /** The same answer. When nothing is open, this person cannot book for the next minutes: long enough to close the account. */
    Bookings stopBooking(UUID userId);

    Payments payments(UUID userId);

    Sales sales(UUID providerId);

    /** The same answer. When nothing is open, nobody can book with this provider for the next minutes. */
    Sales stopSelling(UUID providerId);

    Account account(UUID providerId);

    /** The same questions about a hotel: bookings that came through its link, and its account book. */
    Sales referrals(UUID partnerId);

    /** The same answer. When nothing is open, new bookings earn this hotel nothing for the next minutes. */
    Sales stopReferring(UUID partnerId);

    Account partnerAccount(UUID partnerId);

    /** One of them did not answer, or not clearly. Nothing may be closed then. */
    class UnavailableException extends RuntimeException {

        public UnavailableException(Throwable cause) {
            super("A service that must be asked first did not answer", cause);
        }
    }
}
