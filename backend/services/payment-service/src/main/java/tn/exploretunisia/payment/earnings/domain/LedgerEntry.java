package tn.exploretunisia.payment.earnings.domain;

import java.time.Instant;
import java.util.UUID;

/**
 * One line of what a provider is owed. The sum of all lines is the balance.
 *
 * @param amount     positive when the site owes it to the provider
 * @param scheduleId the session of the booking; its page shows the provider who came
 * @param percent    only for a commission
 * @param accountDigits only of a payout: the end of the bank account it went to
 * @param reversed   a payout that was taken back by a later line
 */
public record LedgerEntry(UUID id, UUID providerId, Type type, long amount, String currency, UUID bookingId, UUID scheduleId,
                          Instant activityAt, Integer percent, String note, String accountDigits, Instant occurredAt, boolean reversed) {

    public enum Type {
        /** The whole price of a booking. */
        GROSS,
        /** What goes back to the traveler. */
        REFUND,
        /** The share of the site. */
        COMMISSION,
        /** Finance sent money to the provider. */
        PAYOUT,
        PAYOUT_REVERSED
    }
}
