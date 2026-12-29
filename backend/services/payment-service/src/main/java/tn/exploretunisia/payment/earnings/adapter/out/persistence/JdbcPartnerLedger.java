package tn.exploretunisia.payment.earnings.adapter.out.persistence;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import tn.exploretunisia.commons.web.MonthRange;
import tn.exploretunisia.payment.earnings.application.port.out.Ledger;
import tn.exploretunisia.payment.earnings.application.port.out.PartnerLedger;
import tn.exploretunisia.payment.earnings.domain.PartnerEntry;
import tn.exploretunisia.payment.earnings.domain.Referral;

import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
class JdbcPartnerLedger implements PartnerLedger {

    private static final String SELECT = """
            SELECT e.id, e.partner_id, e.type, e.amount, e.currency, e.booking_id, e.activity_id, e.activity_title,
                   to_char(e.activity_month, 'YYYY-MM') AS month, e.percent, e.note, e.account_digits, e.occurred_at,
                   EXISTS (SELECT 1 FROM partner_entry r WHERE r.reverses = e.id) AS reversed
              FROM partner_entry e""";

    private final JdbcClient jdbc;

    JdbcPartnerLedger(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public boolean knowsBooking(UUID booking) {
        return jdbc.sql("SELECT EXISTS (SELECT 1 FROM partner_entry WHERE booking_id = ?)").param(booking).query(Boolean.class).single();
    }

    @Override
    public int countBookings(UUID partner) {
        return jdbc.sql("SELECT count(booking_id) FROM partner_entry WHERE partner_id = ?").param(partner).query(Integer.class).single();
    }

    @Override
    public void addShare(Referral referral, UUID booking, YearMonth month, long amount, String currency, int percent, Instant now) {
        jdbc.sql("""
                        INSERT INTO partner_entry (id, partner_id, type, amount, currency, booking_id, activity_id, activity_title, activity_month, percent, occurred_at)
                        VALUES (?, ?, 'SHARE', ?, ?, ?, ?, ?, ?, ?, ?)""")
                .params(UUID.randomUUID(), referral.partnerId(), amount, currency, booking, referral.activityId(), referral.activityTitle(),
                        month.atDay(1), percent, now.atOffset(ZoneOffset.UTC)).update();
    }

    @Override
    public void lock(UUID partner) {
        jdbc.sql("SELECT 1 FROM pg_advisory_xact_lock(hashtextextended('partner-ledger:' || ?::text, 0))").param(partner.toString())
                .query(Integer.class).single();
    }

    @Override
    public void addPayout(UUID partner, long amount, String note, String digits, String key, Instant now) {
        jdbc.sql("""
                        INSERT INTO partner_entry (id, partner_id, type, amount, currency, note, account_digits, request_key, occurred_at)
                        VALUES (?, ?, 'PAYOUT', ?, ?, ?, ?, ?, ?)""")
                .params(UUID.randomUUID(), partner, -amount, Ledger.CURRENCY, note, digits, key, now.atOffset(ZoneOffset.UTC)).update();
    }

    @Override
    public Optional<PartnerEntry> findPayout(UUID partner, String key) {
        return jdbc.sql(SELECT + " WHERE e.partner_id = ? AND e.request_key = ?").params(partner, key).query(PartnerEntry.class).optional();
    }

    @Override
    public Optional<PartnerEntry> findPayout(UUID entry) {
        return jdbc.sql(SELECT + " WHERE e.id = ? AND e.type = 'PAYOUT'").param(entry).query(PartnerEntry.class).optional();
    }

    @Override
    public void reverse(PartnerEntry payout, String note, Instant now) {
        jdbc.sql("""
                        INSERT INTO partner_entry (id, partner_id, type, amount, currency, note, reverses, occurred_at)
                        VALUES (?, ?, 'PAYOUT_REVERSED', ?, ?, ?, ?, ?)""")
                .params(UUID.randomUUID(), payout.partnerId(), -payout.amount(), payout.currency(), note, payout.id(),
                        now.atOffset(ZoneOffset.UTC)).update();
    }

    @Override
    public long balance(UUID partner) {
        return jdbc.sql("SELECT coalesce(sum(amount), 0) FROM partner_entry WHERE partner_id = ?").param(partner).query(Long.class).single();
    }

    @Override
    public List<PartnerEntry> entries(UUID partner, int limit, long offset) {
        return jdbc.sql(SELECT + " WHERE e.partner_id = ? ORDER BY e.sequence DESC LIMIT ? OFFSET ?").params(partner, limit, offset)
                .query(PartnerEntry.class).list();
    }

    @Override
    public long countEntries(UUID partner) {
        return jdbc.sql("SELECT count(*) FROM partner_entry WHERE partner_id = ?").param(partner).query(Long.class).single();
    }

    @Override
    public List<PartnerMonth> months(UUID partner, MonthRange range) {
        return jdbc.sql("""
                        SELECT to_char(activity_month, 'YYYY-MM') AS month, activity_id,
                               (array_agg(activity_title ORDER BY sequence DESC))[1] AS activity_title, sum(amount)::bigint AS earned
                          FROM partner_entry
                         WHERE partner_id = ? AND type = 'SHARE' AND activity_month BETWEEN ? AND ?
                         GROUP BY activity_month, activity_id ORDER BY activity_month, earned DESC, activity_id""")
                .params(partner, range.from().atDay(1), range.to().atDay(1)).query(PartnerMonth.class).list();
    }

    @Override
    public List<Balance> balances(int limit, long offset) {
        return jdbc.sql("""
                        SELECT e.partner_id, p.name, sum(e.amount)::bigint AS balance
                          FROM partner_entry e LEFT JOIN partner_copy p ON p.partner_id = e.partner_id
                         GROUP BY e.partner_id, p.name ORDER BY balance DESC, e.partner_id LIMIT ? OFFSET ?""")
                .params(limit, offset).query(Balance.class).list();
    }

    @Override
    public long countPartners() {
        return jdbc.sql("SELECT count(DISTINCT partner_id) FROM partner_entry").query(Long.class).single();
    }

    @Override
    public Optional<String> nameOf(UUID partner) {
        return jdbc.sql("SELECT name FROM partner_copy WHERE partner_id = ?").param(partner).query(String.class).optional();
    }

    @Override
    public void saveNameUnlessOlder(UUID partner, String name, long version) {
        jdbc.sql("""
                        INSERT INTO partner_copy (partner_id, name, version) VALUES (?, ?, ?)
                        ON CONFLICT (partner_id) DO UPDATE SET name = EXCLUDED.name, version = EXCLUDED.version
                         WHERE partner_copy.version <= EXCLUDED.version""")
                .params(partner, name, version).update();
    }
}
