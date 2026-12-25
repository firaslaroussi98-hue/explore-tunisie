package tn.exploretunisia.review.review.adapter.out.persistence;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import tn.exploretunisia.review.review.domain.ReviewEligibility;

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

    /** Idempotent: a redelivered event changes nothing. */
    public void recordCompleted(UUID bookingId, UUID activityId, UUID customerId) {
        jdbc.sql("""
                        INSERT INTO completed_booking (booking_id, activity_id, customer_id)
                        VALUES (?, ?, ?) ON CONFLICT (booking_id) DO NOTHING
                        """)
                .params(bookingId, activityId, customerId)
                .update();
    }

    /** An unknown booking and somebody else's booking give the same answer. */
    public ReviewEligibility checkEligibility(UUID bookingId, UUID userId) {
        return jdbc.sql("SELECT activity_id FROM completed_booking WHERE booking_id = ? AND customer_id = ?")
                .params(bookingId, userId)
                .query(UUID.class)
                .optional()
                .map(activityId -> ReviewEligibility.eligible(bookingId, userId, activityId))
                .orElseGet(() -> ReviewEligibility.ineligible(bookingId, userId,
                        "Only your own completed bookings can be reviewed"));
    }
}
