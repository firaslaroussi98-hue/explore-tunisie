package tn.exploretunisia.payment.payment.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Audit record for each attempt to start a provider checkout. Provider calls are idempotent
 * on the client side but are still recorded so failures can be investigated.
 */
@Entity
@Table(name = "payment_attempt")
public class PaymentAttempt {

    public enum AttemptStatus {
        INITIATED,
        FAILED
    }

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "payment_id", nullable = false, updatable = false)
    private UUID paymentId;

    @Column(name = "provider", nullable = false, length = 32)
    private String provider;

    @Column(name = "provider_reference", length = 255)
    private String providerReference;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    private AttemptStatus status;

    @Column(name = "error_code", length = 64)
    private String errorCode;

    @Column(name = "error_message", length = 512)
    private String errorMessage;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected PaymentAttempt() {
        // for JPA
    }

    public static PaymentAttempt initiated(UUID paymentId, String provider, String providerReference, Instant now) {
        PaymentAttempt attempt = new PaymentAttempt();
        attempt.id = UUID.randomUUID();
        attempt.paymentId = Objects.requireNonNull(paymentId);
        attempt.provider = provider;
        attempt.providerReference = providerReference;
        attempt.status = AttemptStatus.INITIATED;
        attempt.createdAt = now;
        return attempt;
    }

    public static PaymentAttempt failed(UUID paymentId, String provider, String errorCode,
                                        String errorMessage, Instant now) {
        PaymentAttempt attempt = new PaymentAttempt();
        attempt.id = UUID.randomUUID();
        attempt.paymentId = Objects.requireNonNull(paymentId);
        attempt.provider = provider;
        attempt.status = AttemptStatus.FAILED;
        attempt.errorCode = errorCode;
        attempt.errorMessage = errorMessage;
        attempt.createdAt = now;
        return attempt;
    }

    public UUID getId() {
        return id;
    }

    public UUID getPaymentId() {
        return paymentId;
    }

    public String getProvider() {
        return provider;
    }

    public String getProviderReference() {
        return providerReference;
    }

    public AttemptStatus getStatus() {
        return status;
    }

    public String getErrorCode() {
        return errorCode;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
