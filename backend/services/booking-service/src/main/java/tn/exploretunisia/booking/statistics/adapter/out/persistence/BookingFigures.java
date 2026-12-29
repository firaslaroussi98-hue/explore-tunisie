package tn.exploretunisia.booking.statistics.adapter.out.persistence;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import tn.exploretunisia.commons.web.MonthRange;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Read-only questions over many bookings. */
@Repository
public class BookingFigures {

    /**
     * @param month         such as 2027-05, of the outing
     * @param bookings      paid and not cancelled
     * @param participants  of these bookings
     * @param places        offered by the sessions that were not cancelled
     * @param cancellations of paid bookings, by whomever
     */
    public record Month(String month, int bookings, int participants, int places, int cancellations) {
    }

    /** Nobody has said yet how it went. */
    public record Unmarked(UUID scheduleId, String activityTitle, Instant startAt, int bookings) {
    }

    /**
     * @param bookingId one of its paid bookings: support opens and cancels a session through it
     * @param suspended ACTIVITY or PROVIDER
     */
    public record Endangered(UUID scheduleId, UUID bookingId, String activityTitle, Instant startAt, String suspended, int paidBookings,
                             int participants, long totalAmount, String currency) {
    }

    public static final String ENDANGERED = """
             FROM booking b
             LEFT JOIN activity_copy a ON a.activity_id = b.activity_id
             LEFT JOIN provider_copy p ON p.provider_id = b.provider_id
            WHERE b.status = 'CONFIRMED' AND b.session_end_at > now() AND (a.status = 'SUSPENDED' OR p.status = 'SUSPENDED'
                  -- A trip with nights whose provider lost the licence.
                  OR (a.nights > 0 AND NOT coalesce(p.stays_allowed, false)))""";

    private final JdbcClient jdbc;

    BookingFigures(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public List<Month> months(UUID provider, MonthRange range) {
        return jdbc.sql("""
                        WITH booked AS (
                            SELECT to_char(b.session_start_at AT TIME ZONE 'Africa/Tunis', 'YYYY-MM') AS month,
                                   count(*) FILTER (WHERE b.status IN ('CONFIRMED', 'COMPLETED', 'NO_SHOW')) AS bookings,
                                   coalesce(sum(b.participants_count) FILTER (WHERE b.status IN ('CONFIRMED', 'COMPLETED', 'NO_SHOW')), 0) AS participants,
                                   -- Without an amount nobody had paid.
                                   count(*) FILTER (WHERE b.status = 'CANCELLED' AND c.refund_amount IS NOT NULL) AS cancellations
                              FROM booking b LEFT JOIN booking_cancellation c ON c.booking_id = b.id
                             WHERE b.provider_id = :provider AND b.session_start_at >= :start AND b.session_start_at < :end GROUP BY 1),
                        offered AS (
                            SELECT to_char(start_at AT TIME ZONE 'Africa/Tunis', 'YYYY-MM') AS month, sum(capacity) AS places
                              FROM activity_schedule
                             WHERE provider_id = :provider AND start_at >= :start AND start_at < :end AND status <> 'CANCELLED' GROUP BY 1)
                        SELECT month, coalesce(bookings, 0) AS bookings, coalesce(participants, 0) AS participants,
                               coalesce(places, 0) AS places, coalesce(cancellations, 0) AS cancellations
                          FROM booked FULL JOIN offered USING (month)
                         ORDER BY month""")
                .param("provider", provider).param("start", range.start()).param("end", range.end()).query(Month.class).list();
    }

    /** The oldest first: after a day they count as completed. */
    public List<Unmarked> unmarked(UUID provider, int limit) {
        return jdbc.sql("""
                        SELECT schedule_id, min(activity_title) AS activity_title, min(session_start_at) AS start_at, count(*) AS bookings
                          FROM booking WHERE provider_id = ? AND status = 'CONFIRMED' AND session_end_at <= now()
                         GROUP BY schedule_id ORDER BY start_at, schedule_id LIMIT ?""")
                .params(provider, limit).query(Unmarked.class).list();
    }

    /** People paid for a date that may not take place, the nearest first. */
    public List<Endangered> endangered(int limit, long offset) {
        return jdbc.sql("""
                        SELECT b.schedule_id, min(b.id::text)::uuid AS booking_id, min(b.activity_title) AS activity_title,
                               min(b.session_start_at) AS start_at,
                               CASE WHEN bool_or(p.status = 'SUSPENDED') THEN 'PROVIDER' WHEN bool_or(a.status = 'SUSPENDED') THEN 'ACTIVITY' ELSE 'LICENCE' END AS suspended,
                               count(*) AS paid_bookings, sum(b.participants_count) AS participants,
                               sum(b.total_amount)::bigint AS total_amount, min(b.total_currency) AS currency"""
                        + ENDANGERED + " GROUP BY b.schedule_id ORDER BY start_at, b.schedule_id LIMIT ? OFFSET ?")
                .params(limit, offset).query(Endangered.class).list();
    }

    public long countEndangered() {
        return jdbc.sql("SELECT count(DISTINCT b.schedule_id)" + ENDANGERED).query(Long.class).single();
    }
}
