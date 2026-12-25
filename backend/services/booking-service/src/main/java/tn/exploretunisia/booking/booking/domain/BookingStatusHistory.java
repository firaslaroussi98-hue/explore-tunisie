package tn.exploretunisia.booking.booking.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "booking_status_history")
public class BookingStatusHistory {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "booking_id", nullable = false, updatable = false)
    private UUID bookingId;

    @Enumerated(EnumType.STRING)
    @Column(name = "from_status", length = 32)
    private BookingStatus fromStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "to_status", nullable = false, length = 32)
    private BookingStatus toStatus;

    @Column(name = "changed_by", length = 128)
    private String changedBy;

    @Column(name = "reason", length = 512)
    private String reason;

    @Column(name = "changed_at", nullable = false, updatable = false)
    private Instant changedAt;

    protected BookingStatusHistory() {
        // for JPA
    }

    public static BookingStatusHistory record(UUID bookingId, BookingStatus from, BookingStatus to,
                                              String changedBy, String reason, Instant now) {
        BookingStatusHistory h = new BookingStatusHistory();
        h.id = UUID.randomUUID();
        h.bookingId = bookingId;
        h.fromStatus = from;
        h.toStatus = to;
        h.changedBy = changedBy;
        h.reason = reason;
        h.changedAt = now;
        return h;
    }

    public UUID getId() {
        return id;
    }

    public UUID getBookingId() {
        return bookingId;
    }

    public BookingStatus getFromStatus() {
        return fromStatus;
    }

    public BookingStatus getToStatus() {
        return toStatus;
    }

    public String getChangedBy() {
        return changedBy;
    }

    public String getReason() {
        return reason;
    }

    public Instant getChangedAt() {
        return changedAt;
    }
}
