package tn.exploretunisia.payment.earnings.domain;

import java.time.Instant;
import java.util.UUID;

/**
 * One line of what a hotel is owed. The sum of all lines is the balance.
 *
 * @param amount        positive when the site owes it to the hotel
 * @param month         such as 2027-05, of the outing; only of a share
 * @param occurredAt    when it was written down. Of a share this is nearly the date of the outing: only for finance
 * @param accountDigits only of a payout: the end of the bank account it went to
 * @param reversed      a payout that was taken back by a later line
 */
public record PartnerEntry(UUID id, UUID partnerId, Type type, long amount, String currency, UUID bookingId, UUID activityId,
                           String activityTitle, String month, Integer percent, String note, String accountDigits, Instant occurredAt,
                           boolean reversed) {

    public enum Type {
        /** A part of our commission for a booking that took place. */
        SHARE,
        /** Finance sent money to the hotel. */
        PAYOUT,
        PAYOUT_REVERSED
    }
}
