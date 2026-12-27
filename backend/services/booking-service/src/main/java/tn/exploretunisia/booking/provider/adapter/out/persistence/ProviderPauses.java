package tn.exploretunisia.booking.provider.adapter.out.persistence;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
public class ProviderPauses {

    private static final String LOCK = "(hashtextextended('provider:' || ?::text, 0))";

    private final JdbcClient jdbc;

    ProviderPauses(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** For a booking. Many hold it together, and {@link #hold} waits for all of them. After the customer, before the session. */
    public void share(UUID provider) {
        jdbc.sql("SELECT 1 FROM pg_advisory_xact_lock_shared" + LOCK).param(provider.toString()).query(Integer.class).single();
    }

    public void hold(UUID provider) {
        jdbc.sql("SELECT 1 FROM pg_advisory_xact_lock" + LOCK).param(provider.toString()).query(Integer.class).single();
    }

    /** What ended a moment ago counts too: payment-service may not have written its money down yet. */
    public int openBookings(UUID provider) {
        return jdbc.sql("""
                        SELECT count(*) FROM booking
                         WHERE provider_id = ? AND (status IN ('CONFIRMED', 'PENDING_PAYMENT')
                            OR status IN ('COMPLETED', 'NO_SHOW', 'CANCELLED') AND updated_at > now() - interval '10 minutes')""")
                .param(provider).query(Integer.class).single();
    }

    /** Of all time: those that brought money, so payment-service must have written each of them down. */
    public int earnedBookings(UUID provider) {
        return jdbc.sql("""
                        SELECT count(*) FROM booking b LEFT JOIN booking_cancellation c ON c.booking_id = b.id
                         WHERE b.provider_id = ? AND (b.status IN ('COMPLETED', 'NO_SHOW')
                            OR b.status = 'CANCELLED' AND c.refund_amount < b.total_amount)""")
                .param(provider).query(Integer.class).single();
    }

    /** Long enough for identity-service to close the account and for its event to arrive; short enough if it never does. */
    public void pause(UUID provider) {
        jdbc.sql("""
                        INSERT INTO provider_pause (provider_id, paused_until) VALUES (?, now() + interval '10 minutes')
                        ON CONFLICT (provider_id) DO UPDATE SET paused_until = EXCLUDED.paused_until""").param(provider).update();
    }
}
