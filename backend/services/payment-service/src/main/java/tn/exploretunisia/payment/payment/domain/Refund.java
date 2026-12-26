package tn.exploretunisia.payment.payment.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;
import java.util.UUID;

/** The money of one successful attempt goes back, or a part of it. There is never a second refund for the same attempt. */
@Entity
@Table(name = "refund")
public class Refund {

    public enum RefundStatus {
        REQUESTED,
        /** Sent to the company; its answer is awaited. */
        PROCESSING,
        COMPLETED,
        /** The company refused. */
        FAILED,
        /** The outcome is unknown: sending it again could pay twice, so a person looks first. */
        MANUAL_REQUIRED;

        boolean canBecome(RefundStatus next) {
            return switch (this) {
                case REQUESTED -> next == PROCESSING;
                case PROCESSING -> next == COMPLETED || next == FAILED || next == MANUAL_REQUIRED;
                case FAILED, MANUAL_REQUIRED -> next == REQUESTED || next == COMPLETED;
                case COMPLETED -> false;
            };
        }
    }

    public enum Reason {
        /** It came when the places were gone. */
        LATE_PAYMENT,
        PAID_TWICE,
        BOOKING_CANCELLED
    }

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "payment_id", nullable = false, updatable = false)
    private UUID paymentId;

    @Column(name = "attempt_id", nullable = false, updatable = false)
    private UUID attemptId;

    @Column(name = "amount", nullable = false, updatable = false)
    private long amount;

    @Column(name = "currency", nullable = false, length = 3, updatable = false)
    private String currency;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    private RefundStatus status;

    @Enumerated(EnumType.STRING)
    @Column(name = "reason", nullable = false, length = 500, updatable = false)
    private Reason reason;

    @Column(name = "by_hand", nullable = false)
    private boolean byHand;

    @Column(name = "provider_refund_id", length = 255)
    private String providerRefundId;

    @Column(name = "requested_at", nullable = false, updatable = false)
    private Instant requestedAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    protected Refund() {
        // for JPA
    }

    public static Refund of(Payment payment, UUID attemptId, Reason reason, long amount, Instant now) {
        if (amount <= 0 || amount > payment.getAmount()) {
            throw new IllegalArgumentException("A refund of " + amount + " for a payment of " + payment.getAmount());
        }
        Refund refund = new Refund();
        refund.id = UUID.randomUUID();
        refund.paymentId = payment.getId();
        refund.attemptId = attemptId;
        refund.amount = amount;
        refund.currency = payment.getCurrency();
        refund.status = RefundStatus.REQUESTED;
        refund.reason = reason;
        refund.requestedAt = now;
        refund.updatedAt = now;
        return refund;
    }

    public void become(RefundStatus next, Instant now) {
        if (!status.canBecome(next)) {
            throw PaymentDomainException.refund(status, next);
        }
        status = next;
        updatedAt = now;
    }

    /** Nothing was sent: the payment company can only return everything. */
    public void needsHand(Instant now) {
        become(RefundStatus.MANUAL_REQUIRED, now);
        byHand = true;
    }

    /** Finance tries the payment company again. */
    public void sendAgain(Instant now) {
        become(RefundStatus.REQUESTED, now);
        byHand = false;
    }

    public void complete(String reference, Instant now) {
        become(RefundStatus.COMPLETED, now);
        providerRefundId = reference;
        completedAt = now;
    }

    public UUID getId() {
        return id;
    }

    public UUID getPaymentId() {
        return paymentId;
    }

    public UUID getAttemptId() {
        return attemptId;
    }

    public long getAmount() {
        return amount;
    }

    public String getCurrency() {
        return currency;
    }

    public RefundStatus getStatus() {
        return status;
    }

    public boolean isByHand() {
        return byHand;
    }

    public Reason getReason() {
        return reason;
    }

    public Instant getRequestedAt() {
        return requestedAt;
    }

    public Instant getCompletedAt() {
        return completedAt;
    }
}
