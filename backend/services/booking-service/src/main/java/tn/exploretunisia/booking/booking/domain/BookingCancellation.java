package tn.exploretunisia.booking.booking.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/**
 * Who cancelled a booking, why, and how much was to be given back. payment-service sends the money; a booking may be
 * CANCELLED while its refund is on its way.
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

    @Enumerated(EnumType.STRING)
    @Column(name = "cancelled_by", nullable = false, length = 16, updatable = false)
    private CancelledBy cancelledBy;

    /** Empty when nobody had paid. */
    @Column(name = "refund_amount", updatable = false)
    private Long refundAmount;

    @Column(name = "reason", length = 512)
    private String reason;

    @Column(name = "cancelled_at", nullable = false, updatable = false)
    private Instant cancelledAt;

    protected BookingCancellation() {
        // for JPA
    }

    public static BookingCancellation of(UUID bookingId, CancelledBy cancelledBy, String requestedBy, String reason,
                                         Long refundAmount, Instant now) {
        BookingCancellation c = new BookingCancellation();
        c.id = UUID.randomUUID();
        c.bookingId = bookingId;
        c.cancelledBy = cancelledBy;
        c.refundAmount = refundAmount;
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

    public CancelledBy getCancelledBy() {
        return cancelledBy;
    }

    public Long getRefundAmount() {
        return refundAmount;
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
