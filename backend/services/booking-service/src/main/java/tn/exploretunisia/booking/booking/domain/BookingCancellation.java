package tn.exploretunisia.booking.booking.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/**
 * Records a cancellation request. Refunds are modelled and tracked by the payment
 * service; a booking may be CANCELLED while its refund remains pending.
 */
@Entity
@Table(name = "booking_cancellation")
public class BookingCancellation {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "booking_id", nullable = false, unique = true, updatable = false)
    private UUID bookingId;

    @Column(name = "requested_by", nullable = false, length = 128)
    private String requestedBy;

    @Column(name = "reason", length = 512)
    private String reason;

    @Column(name = "cancelled_at", nullable = false, updatable = false)
    private Instant cancelledAt;

    protected BookingCancellation() {
        // for JPA
    }

    public static BookingCancellation of(UUID bookingId, String requestedBy, String reason, Instant now) {
        BookingCancellation c = new BookingCancellation();
        c.id = UUID.randomUUID();
        c.bookingId = bookingId;
        c.requestedBy = requestedBy;
        c.reason = reason;
        c.cancelledAt = now;
        return c;
    }

    public UUID getId() {
        return id;
    }

    public UUID getBookingId() {
        return bookingId;
    }

    public String getRequestedBy() {
        return requestedBy;
    }

    public String getReason() {
        return reason;
    }

    public Instant getCancelledAt() {
        return cancelledAt;
    }
}
