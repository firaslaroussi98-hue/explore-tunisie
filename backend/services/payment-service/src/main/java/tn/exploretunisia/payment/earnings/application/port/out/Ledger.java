package tn.exploretunisia.payment.earnings.application.port.out;

import tn.exploretunisia.commons.web.MonthRange;
import tn.exploretunisia.payment.earnings.domain.LedgerEntry;
import tn.exploretunisia.payment.earnings.domain.LedgerEntry.Type;
import tn.exploretunisia.payment.earnings.domain.Sale;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Only accepts new lines. */
public interface Ledger {

    String CURRENCY = "TND";

    record Balance(UUID providerId, String businessName, long balance) {
    }

    boolean knowsBooking(UUID booking);

    int countBookings(UUID provider);

    void add(Type type, long amount, String currency, UUID booking, Sale sale, Integer percent, Instant now);

    /** Payouts of one provider wait for each other until the transaction ends, so two never use the same balance. */
    void lock(UUID provider);

    /** @param digits the end of the bank account it went to; empty when it was paid another way */
    void addPayout(UUID provider, long amount, String note, String digits, String key, Instant now);

    Optional<LedgerEntry> findPayout(UUID provider, String key);

    Optional<LedgerEntry> findPayout(UUID entry);

    void reverse(LedgerEntry payout, String note, Instant now);

    long balance(UUID provider);

    /** The newest first. */
    List<LedgerEntry> entries(UUID provider, int limit, long offset);

    /** Written down in these months, the oldest first. */
    List<LedgerEntry> entries(UUID provider, MonthRange range);

    long balanceBefore(UUID provider, OffsetDateTime moment);

    long countEntries(UUID provider);

    /** @param month such as 2027-05, of the outing and not of the transfer */
    record Month(String month, long sales, long commission, long earned) {
    }

    /** Only months with earnings. Payouts do not count: they are how the money moves, not how it was earned. */
    List<Month> months(UUID provider, MonthRange range);

    /** Every provider who ever earned something, the largest debt first. */
    List<Balance> balances(int limit, long offset);

    long countProviders();

    Optional<String> nameOf(UUID provider);

    void saveNameUnlessOlder(UUID provider, String name, long version);
}
