package tn.exploretunisia.payment.payment.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Refund aggregate, independent from both booking cancellation and payment status.
 */
@Entity
@Table(name = "refund")
public class Refund {

    public enum RefundStatus {
        REQUESTED,
        PROCESSING,
        COMPLETED,
        FAILED;

        public boolean canTransitionTo(RefundStatus target) {
            return switch (this) {
                case REQUESTED -> target == PROCESSING || target == COMPLETED || target == FAILED;
                case PROCESSING -> target == COMPLETED || target == FAILED;
                case COMPLETED, FAILED -> false;
            };
        }
    }

    private static final int MAX_REASON = 500;

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "payment_id", nullable = false, updatable = false)
    private UUID paymentId;

    @Column(name = "amount", nullable = false, updatable = false)
    private long amount;

    @Column(name = "currency", nullable = false, length = 3, updatable = false)
    private String currency;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    private RefundStatus status;

    @Column(name = "reason", length = 500)
    private String reason;

    @Column(name = "provider_refund_id", length = 255)
    private String providerRefundId;

    @Column(name = "requested_by", length = 128)
    private String requestedBy;

    @Column(name = "idempotency_key", nullable = false, unique = true, length = 128, updatable = false)
    private String idempotencyKey;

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

    public static Refund request(UUID paymentId, long amount, String currency, String reason,
                                 String requestedBy, String idempotencyKey, Instant now) {
        Objects.requireNonNull(paymentId);
        if (amount <= 0) {
            throw new PaymentDomainException("Refund amount must be positive");
        }
        Refund refund = new Refund();
        refund.id = UUID.randomUUID();
        refund.paymentId = paymentId;
        refund.amount = amount;
        refund.currency = currency;
        refund.status = RefundStatus.REQUESTED;
        refund.reason = reason != null && reason.length() > MAX_REASON ? reason.substring(0, MAX_REASON) : reason;
        refund.requestedBy = requestedBy;
        refund.idempotencyKey = idempotencyKey;
        refund.requestedAt = now;
        refund.updatedAt = now;
        return refund;
    }

    public void startProcessing(Instant now) {
        transitionTo(RefundStatus.PROCESSING, now);
    }

    public void complete(String providerRefundId, Instant now) {
        transitionTo(RefundStatus.COMPLETED, now);
        this.providerRefundId = providerRefundId;
        this.completedAt = now;
    }

    public void fail(Instant now) {
        transitionTo(RefundStatus.FAILED, now);
        this.completedAt = now;
    }

    private void transitionTo(RefundStatus target, Instant now) {
        if (status == target) {
            return;
        }
        if (!status.canTransitionTo(target)) {
            throw new PaymentDomainException("Cannot move refund from " + status + " to " + target);
        }
        this.status = target;
        this.updatedAt = now;
    }

    public UUID getId() {
        return id;
    }

    public UUID getPaymentId() {
        return paymentId;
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

    public String getReason() {
        return reason;
    }

    public String getProviderRefundId() {
        return providerRefundId;
    }

    public String getRequestedBy() {
        return requestedBy;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    public Instant getRequestedAt() {
        return requestedAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public Instant getCompletedAt() {
        return completedAt;
    }
}
