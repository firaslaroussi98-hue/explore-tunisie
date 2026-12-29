package tn.exploretunisia.booking.partner.adapter.out.persistence;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public class PartnerCopies {

    private static final String LOCK = "(hashtextextended('partner:' || ?::text, 0))";

    private final JdbcClient jdbc;

    PartnerCopies(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<UUID> withCode(String code) {
        return jdbc.sql("SELECT partner_id FROM partner_copy WHERE code = ?").param(code).query(UUID.class).optional();
    }

    public Optional<UUID> ofBooking(UUID booking) {
        return jdbc.sql("SELECT partner_id FROM booking WHERE id = ? AND partner_id IS NOT NULL").param(booking).query(UUID.class).optional();
    }

    /** Ask only while holding {@link #share}. */
    public boolean mayEarn(UUID partner, UUID customer) {
        return jdbc.sql("""
                        SELECT count(*) FROM partner_copy p
                         WHERE p.partner_id = ? AND p.status = 'ACTIVE' AND p.user_id <> ?
                           AND NOT EXISTS (SELECT 1 FROM partner_pause s WHERE s.partner_id = p.partner_id AND s.paused_until > now())""")
                .params(partner, customer).query(Integer.class).single() == 1;
    }

    /** For a booking. Many hold it together, and {@link #hold} waits for all of them. After the provider, before the session. */
    public void share(UUID partner) {
        jdbc.sql("SELECT 1 FROM pg_advisory_xact_lock_shared" + LOCK).param(partner.toString()).query(Integer.class).single();
    }

    public void hold(UUID partner) {
        jdbc.sql("SELECT 1 FROM pg_advisory_xact_lock" + LOCK).param(partner.toString()).query(Integer.class).single();
    }

    /** What ended a moment ago counts too: payment-service may not have written the share down yet. */
    public int openBookings(UUID partner) {
        return jdbc.sql("""
                        SELECT count(*) FROM booking
                         WHERE partner_id = ? AND (status IN ('CONFIRMED', 'PENDING_PAYMENT')
                            OR status IN ('COMPLETED', 'NO_SHOW') AND updated_at > now() - interval '10 minutes')""")
                .param(partner).query(Integer.class).single();
    }

    /** Of all time. A cancelled booking earns a hotel nothing, even when a part of the price was kept. */
    public int earnedBookings(UUID partner) {
        return jdbc.sql("SELECT count(*) FROM booking WHERE partner_id = ? AND status IN ('COMPLETED', 'NO_SHOW')")
                .param(partner).query(Integer.class).single();
    }

    /** Long enough for identity-service to close the account and for its event to arrive; short enough if it never does. */
    public void pause(UUID partner) {
        jdbc.sql("""
                        INSERT INTO partner_pause (partner_id, paused_until) VALUES (?, now() + interval '10 minutes')
                        ON CONFLICT (partner_id) DO UPDATE SET paused_until = EXCLUDED.paused_until""").param(partner).update();
    }

    public void saveUnlessOlder(UUID partner, UUID user, String code, String status, long version) {
        jdbc.sql("""
                        INSERT INTO partner_copy (partner_id, user_id, code, status, version) VALUES (:partner, :user, :code, :status, :version)
                        ON CONFLICT (partner_id) DO UPDATE SET user_id = EXCLUDED.user_id, code = EXCLUDED.code, status = EXCLUDED.status,
                               version = EXCLUDED.version
                         WHERE partner_copy.version <= EXCLUDED.version""")
                .param("partner", partner).param("user", user).param("code", code).param("status", status).param("version", version).update();
    }
}
