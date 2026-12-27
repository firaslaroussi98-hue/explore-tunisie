package tn.exploretunisia.payment.earnings.adapter.out.persistence;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import tn.exploretunisia.commons.web.MonthRange;
import tn.exploretunisia.payment.earnings.application.port.out.Ledger;
import tn.exploretunisia.payment.earnings.domain.LedgerEntry;
import tn.exploretunisia.payment.earnings.domain.LedgerEntry.Type;
import tn.exploretunisia.payment.earnings.domain.Sale;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
class JdbcLedger implements Ledger {

    private static final String SELECT = """
            SELECT e.id, e.provider_id, e.type, e.amount, e.currency, e.booking_id, e.schedule_id, e.activity_at, e.percent, e.note, e.account_digits,
                   e.occurred_at, EXISTS (SELECT 1 FROM ledger_entry r WHERE r.reverses = e.id) AS reversed
              FROM ledger_entry e""";

    private final JdbcClient jdbc;

    JdbcLedger(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public boolean knowsBooking(UUID booking) {
        return jdbc.sql("SELECT EXISTS (SELECT 1 FROM ledger_entry WHERE booking_id = ?)").param(booking).query(Boolean.class).single();
    }

    @Override
    public int countBookings(UUID provider) {
        return jdbc.sql("SELECT count(DISTINCT booking_id) FROM ledger_entry WHERE provider_id = ?").param(provider).query(Integer.class).single();
    }

    @Override
    public void add(Type type, long amount, String currency, UUID booking, Sale sale, Integer percent, Instant now) {
        jdbc.sql("""
                        INSERT INTO ledger_entry (id, provider_id, type, amount, currency, booking_id, schedule_id, activity_at, percent, occurred_at)
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)""")
                .params(UUID.randomUUID(), sale.providerId(), type.name(), amount, currency, booking, sale.scheduleId(),
                        sale.startAt().atOffset(ZoneOffset.UTC), percent, now.atOffset(ZoneOffset.UTC)).update();
    }

    @Override
    public void lock(UUID provider) {
        jdbc.sql("SELECT 1 FROM pg_advisory_xact_lock(hashtextextended('ledger:' || ?::text, 0))").param(provider.toString())
                .query(Integer.class).single();
    }

    @Override
    public void addPayout(UUID provider, long amount, String note, String digits, String key, Instant now) {
        jdbc.sql("""
                        INSERT INTO ledger_entry (id, provider_id, type, amount, currency, note, account_digits, request_key, occurred_at)
                        VALUES (?, ?, 'PAYOUT', ?, ?, ?, ?, ?, ?)""")
                .params(UUID.randomUUID(), provider, -amount, CURRENCY, note, digits, key, now.atOffset(ZoneOffset.UTC)).update();
    }

    @Override
    public Optional<LedgerEntry> findPayout(UUID provider, String key) {
        return jdbc.sql(SELECT + " WHERE e.provider_id = ? AND e.request_key = ?").params(provider, key).query(LedgerEntry.class).optional();
    }

    @Override
    public Optional<LedgerEntry> findPayout(UUID entry) {
        return jdbc.sql(SELECT + " WHERE e.id = ? AND e.type = 'PAYOUT'").param(entry).query(LedgerEntry.class).optional();
    }

    @Override
    public void reverse(LedgerEntry payout, String note, Instant now) {
        jdbc.sql("""
                        INSERT INTO ledger_entry (id, provider_id, type, amount, currency, note, reverses, occurred_at)
                        VALUES (?, ?, 'PAYOUT_REVERSED', ?, ?, ?, ?, ?)""")
                .params(UUID.randomUUID(), payout.providerId(), -payout.amount(), payout.currency(), note, payout.id(),
                        now.atOffset(ZoneOffset.UTC)).update();
    }

    @Override
    public long balance(UUID provider) {
        return jdbc.sql("SELECT coalesce(sum(amount), 0) FROM ledger_entry WHERE provider_id = ?").param(provider).query(Long.class).single();
    }

    @Override
    public List<LedgerEntry> entries(UUID provider, int limit, long offset) {
        return jdbc.sql(SELECT + " WHERE e.provider_id = ? ORDER BY e.sequence DESC LIMIT ? OFFSET ?").params(provider, limit, offset)
                .query(LedgerEntry.class).list();
    }

    @Override
    public List<LedgerEntry> entries(UUID provider, MonthRange range) {
        return jdbc.sql(SELECT + " WHERE e.provider_id = ? AND e.occurred_at >= ? AND e.occurred_at < ? ORDER BY e.occurred_at, e.sequence")
                .params(provider, range.start(), range.end()).query(LedgerEntry.class).list();
    }

    @Override
    public long balanceBefore(UUID provider, OffsetDateTime moment) {
        return jdbc.sql("SELECT coalesce(sum(amount), 0) FROM ledger_entry WHERE provider_id = ? AND occurred_at < ?")
                .params(provider, moment).query(Long.class).single();
    }

    @Override
    public long countEntries(UUID provider) {
        return jdbc.sql("SELECT count(*) FROM ledger_entry WHERE provider_id = ?").param(provider).query(Long.class).single();
    }

    @Override
    public List<Month> months(UUID provider, MonthRange range) {
        return jdbc.sql("""
                        SELECT to_char(activity_at AT TIME ZONE 'Africa/Tunis', 'YYYY-MM') AS month,
                               sum(amount) FILTER (WHERE type IN ('GROSS', 'REFUND'))::bigint AS sales,
                               (-coalesce(sum(amount) FILTER (WHERE type = 'COMMISSION'), 0))::bigint AS commission,
                               sum(amount)::bigint AS earned
                          FROM ledger_entry
                         WHERE provider_id = ? AND booking_id IS NOT NULL AND activity_at >= ? AND activity_at < ?
                         GROUP BY 1 ORDER BY 1""")
                .params(provider, range.start(), range.end()).query(Month.class).list();
    }

    @Override
    public List<Balance> balances(int limit, long offset) {
        return jdbc.sql("""
                        SELECT e.provider_id, p.business_name, sum(e.amount)::bigint AS balance
                          FROM ledger_entry e LEFT JOIN provider_copy p ON p.provider_id = e.provider_id
                         GROUP BY e.provider_id, p.business_name ORDER BY balance DESC, e.provider_id LIMIT ? OFFSET ?""")
                .params(limit, offset).query(Balance.class).list();
    }

    @Override
    public long countProviders() {
        return jdbc.sql("SELECT count(DISTINCT provider_id) FROM ledger_entry").query(Long.class).single();
    }

    @Override
    public Optional<String> nameOf(UUID provider) {
        return jdbc.sql("SELECT business_name FROM provider_copy WHERE provider_id = ?").param(provider).query(String.class).optional();
    }

    @Override
    public void saveNameUnlessOlder(UUID provider, String name, long version) {
        jdbc.sql("""
                        INSERT INTO provider_copy (provider_id, business_name, version) VALUES (?, ?, ?)
                        ON CONFLICT (provider_id) DO UPDATE SET business_name = EXCLUDED.business_name, version = EXCLUDED.version
                         WHERE provider_copy.version <= EXCLUDED.version""")
                .params(provider, name, version).update();
    }
}
