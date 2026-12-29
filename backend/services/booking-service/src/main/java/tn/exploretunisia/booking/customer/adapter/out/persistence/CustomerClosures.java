package tn.exploretunisia.booking.customer.adapter.out.persistence;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

@Repository
public class CustomerClosures {

    /**
     * @param upcomingBookings  paid, and not over yet
     * @param waitingForPayment places are held
     * @param refundsStarting   cancelled moments ago: payment-service may not have heard of it
     */
    public record Obligations(int upcomingBookings, int waitingForPayment, int refundsStarting) {

        public boolean isEmpty() {
            return upcomingBookings == 0 && waitingForPayment == 0 && refundsStarting == 0;
        }
    }

    private final JdbcClient jdbc;

    CustomerClosures(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public Obligations obligations(UUID customer) {
        return jdbc.sql("""
                        SELECT count(*) FILTER (WHERE b.status = 'CONFIRMED' AND b.session_end_at > now()) AS upcoming_bookings,
                               count(*) FILTER (WHERE b.status = 'PENDING_PAYMENT') AS waiting_for_payment,
                               count(*) FILTER (WHERE c.refund_amount > 0 AND c.cancelled_at > now() - interval '10 minutes') AS refunds_starting
                          FROM booking b LEFT JOIN booking_cancellation c ON c.booking_id = b.id WHERE b.customer_id = ?""")
                .param(customer).query(Obligations.class).single();
    }

    /** Long enough for identity-service to close the account and for its event to arrive; short enough if it never does. */
    public void pause(UUID customer) {
        jdbc.sql("""
                        INSERT INTO customer_closure (customer_id, paused_until) VALUES (?, now() + interval '10 minutes')
                        ON CONFLICT (customer_id) DO UPDATE SET paused_until = EXCLUDED.paused_until""").param(customer).update();
    }

    public boolean isStopped(UUID customer) {
        return jdbc.sql("SELECT EXISTS (SELECT 1 FROM customer_closure WHERE customer_id = ? AND (closed OR paused_until > now()))")
                .param(customer).query(Boolean.class).single();
    }

    /** Does nothing when a newer version is already here. */
    public void setClosedUnlessOlder(UUID customer, boolean closed, long version) {
        jdbc.sql("""
                        INSERT INTO customer_closure (customer_id, closed, version) VALUES (?, ?, ?)
                        ON CONFLICT (customer_id) DO UPDATE SET closed = EXCLUDED.closed, version = EXCLUDED.version
                         WHERE customer_closure.version < EXCLUDED.version""").params(customer, closed, version).update();
    }

    public Set<UUID> closedAmong(Collection<UUID> customers) {
        return customers.isEmpty() ? Set.of() : new HashSet<>(jdbc.sql(
                "SELECT customer_id FROM customer_closure WHERE closed AND customer_id IN (:customers)")
                .param("customers", customers).query(UUID.class).list());
    }

    /** The bookings stay, for the provider and the accounts. Who made them, and what they wrote, does not. */
    public void erase(UUID customer) {
        jdbc.sql("""
                        UPDATE booking SET contact_name = NULL, contact_phone = NULL, pickup_address = NULL, updated_at = now(), version = version + 1
                         WHERE customer_id = ? AND (contact_name IS NOT NULL OR contact_phone IS NOT NULL OR pickup_address IS NOT NULL)""").param(customer).update();
        jdbc.sql("UPDATE booking_cancellation SET reason = NULL WHERE requested_by = ? AND reason IS NOT NULL")
                .param(customer.toString()).update();
        jdbc.sql("UPDATE booking_status_history SET reason = NULL WHERE changed_by = ? AND reason IS NOT NULL")
                .param(customer.toString()).update();
    }
}
