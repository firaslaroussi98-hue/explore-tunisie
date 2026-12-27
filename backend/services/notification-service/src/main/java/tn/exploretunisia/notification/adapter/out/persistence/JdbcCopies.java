package tn.exploretunisia.notification.adapter.out.persistence;

import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import tn.exploretunisia.notification.application.Copies;
import tn.exploretunisia.notification.domain.BookingCopy;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
class JdbcCopies implements Copies {

    private static final RowMapper<BookingCopy> BOOKING = (row, n) -> new BookingCopy(
            row.getObject("booking_id", UUID.class), row.getLong("version"), row.getObject("customer_id", UUID.class),
            row.getObject("provider_id", UUID.class), row.getObject("schedule_id", UUID.class),
            row.getString("activity_title"), row.getString("language"),
            row.getObject("start_at", OffsetDateTime.class).toInstant(), row.getInt("participants"), row.getString("status"));

    private final JdbcClient jdbc;

    JdbcCopies(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public boolean save(BookingCopy booking, Instant remindAt) {
        return jdbc.sql("""
                        INSERT INTO booking_copy (booking_id, version, customer_id, provider_id, schedule_id, activity_title,
                                                  language, start_at, participants, status, remind_at)
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                        ON CONFLICT (booking_id) DO UPDATE
                           SET version = EXCLUDED.version, activity_title = EXCLUDED.activity_title,
                               language = EXCLUDED.language, start_at = EXCLUDED.start_at,
                               participants = EXCLUDED.participants, status = EXCLUDED.status, remind_at = EXCLUDED.remind_at
                         WHERE booking_copy.version < EXCLUDED.version
                        """)
                .params(booking.bookingId(), booking.version(), booking.customerId(), booking.providerId(),
                        booking.scheduleId(), booking.activityTitle(), booking.language(), at(booking.startAt()),
                        booking.participants(), booking.status(), remindAt == null ? null : at(remindAt))
                .update() == 1;
    }

    @Override
    public Optional<BookingCopy> booking(UUID bookingId) {
        return jdbc.sql("SELECT * FROM booking_copy WHERE booking_id = ?").param(bookingId).query(BOOKING).optional();
    }

    @Override
    public List<BookingCopy> takeDueReminders(Instant now, int most) {
        return jdbc.sql("""
                        UPDATE booking_copy SET remind_at = NULL
                         WHERE booking_id IN (SELECT booking_id FROM booking_copy WHERE remind_at <= ?
                                               ORDER BY remind_at LIMIT ? FOR UPDATE SKIP LOCKED)
                        RETURNING *
                        """)
                .params(at(now), most).query(BOOKING).list();
    }

    @Override
    public boolean saveProvider(UUID providerId, long version, UUID userId) {
        // The same version comes again when identity-service announces everybody once more.
        return jdbc.sql("""
                        INSERT INTO provider_copy (provider_id, version, user_id) VALUES (?, ?, ?)
                        ON CONFLICT (provider_id) DO UPDATE SET version = EXCLUDED.version, user_id = EXCLUDED.user_id
                         WHERE provider_copy.version <= EXCLUDED.version
                        """)
                .params(providerId, version, userId).update() == 1;
    }

    @Override
    public Optional<UUID> userOf(UUID providerId) {
        return jdbc.sql("SELECT user_id FROM provider_copy WHERE provider_id = ?").param(providerId)
                .query(UUID.class).optional();
    }

    @Override
    public boolean saveAccount(UUID userId, boolean closed, long version) {
        return jdbc.sql("""
                        INSERT INTO account_closure (user_id, closed, version) VALUES (?, ?, ?)
                        ON CONFLICT (user_id) DO UPDATE SET closed = EXCLUDED.closed, version = EXCLUDED.version
                         WHERE account_closure.version < EXCLUDED.version""").params(userId, closed, version).update() == 1;
    }

    @Override
    public boolean isClosed(UUID userId) {
        return jdbc.sql("SELECT EXISTS (SELECT 1 FROM account_closure WHERE user_id = ? AND closed)").param(userId)
                .query(Boolean.class).single();
    }

    @Override
    public int deleteBookingsBefore(Instant start) {
        return jdbc.sql("DELETE FROM booking_copy WHERE start_at < ?").param(at(start)).update();
    }

    private static OffsetDateTime at(Instant instant) {
        return instant.atOffset(ZoneOffset.UTC);
    }
}
