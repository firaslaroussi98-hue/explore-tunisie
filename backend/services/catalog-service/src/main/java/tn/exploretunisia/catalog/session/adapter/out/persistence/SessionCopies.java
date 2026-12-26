package tn.exploretunisia.catalog.session.adapter.out.persistence;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;

@Repository
public class SessionCopies {

    private final JdbcClient jdbc;

    public SessionCopies(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Does nothing when a newer version is already here. */
    public void saveUnlessOlder(UUID sessionId, long version, UUID activityId, Instant startAt,
                                Instant bookingClosesAt, String status, int remaining, int reserved) {
        jdbc.sql("""
                        INSERT INTO session_copy (session_id, activity_id, start_at, booking_closes_at, status, remaining, reserved, version)
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                        ON CONFLICT (session_id) DO UPDATE
                           SET activity_id = EXCLUDED.activity_id, start_at = EXCLUDED.start_at,
                               booking_closes_at = EXCLUDED.booking_closes_at, status = EXCLUDED.status,
                               remaining = EXCLUDED.remaining, reserved = EXCLUDED.reserved, version = EXCLUDED.version
                         WHERE session_copy.version <= EXCLUDED.version
                        """)
                .params(sessionId, activityId, startAt.atOffset(ZoneOffset.UTC),
                        bookingClosesAt.atOffset(ZoneOffset.UTC), status, remaining, reserved, version)
                .update();
    }
}
