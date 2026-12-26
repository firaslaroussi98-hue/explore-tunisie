package tn.exploretunisia.review.review.adapter.out.persistence;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import tn.exploretunisia.review.review.domain.CompletedBooking;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

/**
 * Local copy of completed bookings, fed by {@code booking.completed} events. It decides who
 * may review without calling booking-service.
 */
@Repository
public class CompletedBookingRepository {

    private final JdbcClient jdbc;

    public CompletedBookingRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Completed is the last state of a booking, so the first event says it all. */
    public void recordCompleted(CompletedBooking booking) {
        jdbc.sql("""
                        INSERT INTO completed_booking
                            (booking_id, activity_id, customer_id, provider_id, activity_title, start_at, end_at)
                        VALUES (?, ?, ?, ?, ?, ?, ?) ON CONFLICT (booking_id) DO NOTHING
                        """)
                .params(booking.bookingId(), booking.activityId(), booking.customerId(), booking.providerId(),
                        booking.activityTitle(), booking.startAt().atOffset(ZoneOffset.UTC), booking.endAt().atOffset(ZoneOffset.UTC))
                .update();
    }

    /** An unknown booking and somebody else's booking give the same answer. */
    public Optional<CompletedBooking> find(UUID bookingId, UUID customerId) {
        return jdbc.sql("SELECT * FROM completed_booking WHERE booking_id = ? AND customer_id = ?")
                .params(bookingId, customerId)
                .query((row, n) -> new CompletedBooking(bookingId, row.getObject("activity_id", UUID.class),
                        row.getObject("provider_id", UUID.class), customerId, row.getString("activity_title"),
                        instant(row.getObject("start_at", OffsetDateTime.class)),
                        instant(row.getObject("end_at", OffsetDateTime.class))))
                .optional();
    }

    private static Instant instant(OffsetDateTime time) {
        return time == null ? null : time.toInstant();
    }
}
