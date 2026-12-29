package tn.exploretunisia.payment.earnings.application.port.out;

import tn.exploretunisia.commons.web.MonthRange;
import tn.exploretunisia.payment.earnings.domain.PartnerEntry;
import tn.exploretunisia.payment.earnings.domain.Referral;

import java.time.Instant;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** The book of the hotels, apart from the one of the providers. Only accepts new lines. */
public interface PartnerLedger {

    record Balance(UUID partnerId, String name, long balance) {
    }

    boolean knowsBooking(UUID booking);

    int countBookings(UUID partner);

    void addShare(Referral referral, UUID booking, YearMonth month, long amount, String currency, int percent, Instant now);

    /** Payouts of one hotel wait for each other until the transaction ends, so two never use the same balance. */
    void lock(UUID partner);

    /** @param digits the end of the bank account it went to; empty when it was paid another way */
    void addPayout(UUID partner, long amount, String note, String digits, String key, Instant now);

    Optional<PartnerEntry> findPayout(UUID partner, String key);

    Optional<PartnerEntry> findPayout(UUID entry);

    void reverse(PartnerEntry payout, String note, Instant now);

    long balance(UUID partner);

    /** The newest first. */
    List<PartnerEntry> entries(UUID partner, int limit, long offset);

    long countEntries(UUID partner);

    /** @param month such as 2027-05, of the outing and not of the transfer */
    record PartnerMonth(String month, UUID activityId, String activityTitle, long earned) {
    }

    /** One line for each activity of a month. */
    List<PartnerMonth> months(UUID partner, MonthRange range);

    /** Every hotel that ever earned something, the largest debt first. */
    List<Balance> balances(int limit, long offset);

    long countPartners();

    Optional<String> nameOf(UUID partner);

    void saveNameUnlessOlder(UUID partner, String name, long version);
}
