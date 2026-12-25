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
 * Payment aggregate. Payment status is intentionally independent from booking status:
 * a booking can be cancelled while its refund is still pending.
 *
 * <p>Only a verified provider webhook may move a payment to SUCCEEDED or FAILED.</p>
 */
@Entity
@Table(name = "payment")
public class Payment {

    public enum PaymentStatus {
        PENDING,
        SUCCEEDED,
        FAILED,
        EXPIRED;

        public boolean isTerminal() {
            return this != PENDING;
        }
    }

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "booking_id", nullable = false, unique = true, updatable = false)
    private UUID bookingId;

    @Column(name = "customer_id", nullable = false, updatable = false)
    private UUID customerId;

    @Column(name = "amount", nullable = false, updatable = false)
    private long amount;

    @Column(name = "currency", nullable = false, length = 3, updatable = false)
    private String currency;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    private PaymentStatus status;

    @Column(name = "provider", nullable = false, length = 32)
    private String provider;

    @Column(name = "provider_reference", length = 255)
    private String providerReference;

    @Column(name = "checkout_url", length = 1024)
    private String checkoutUrl;

    @Column(name = "idempotency_key", nullable = false, unique = true, length = 128, updatable = false)
    private String idempotencyKey;

    @Column(name = "expires_at")
    private Instant expiresAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    protected Payment() {
        // for JPA
    }

    public static Payment createForBooking(UUID bookingId, UUID customerId, long amount, String currency,
                                           String provider, String idempotencyKey, Instant expiresAt, Instant now) {
        Objects.requireNonNull(bookingId, "bookingId");
        Objects.requireNonNull(customerId, "customerId");
        Objects.requireNonNull(currency, "currency");
        if (amount <= 0) {
            throw new PaymentDomainException("Payment amount must be positive");
        }

        Payment payment = new Payment();
        payment.id = UUID.randomUUID();
        payment.bookingId = bookingId;
        payment.customerId = customerId;
        payment.amount = amount;
        payment.currency = currency;
        payment.status = PaymentStatus.PENDING;
        payment.provider = provider == null ? "none" : provider;
        payment.idempotencyKey = idempotencyKey;
        payment.expiresAt = expiresAt;
        payment.createdAt = now;
        payment.updatedAt = now;
        return payment;
    }

    public void attachCheckout(String provider, String providerReference, String checkoutUrl,
                               Instant expiresAt, Instant now) {
        if (status != PaymentStatus.PENDING) {
            throw new PaymentDomainException("Cannot start checkout for a payment in status " + status);
        }
        this.provider = provider;
        this.providerReference = providerReference;
        this.checkoutUrl = checkoutUrl;
        // The places are only held until the first expiry: a checkout may shorten it, never extend it.
        if (expiresAt != null && (this.expiresAt == null || expiresAt.isBefore(this.expiresAt))) {
            this.expiresAt = expiresAt;
        }
        this.updatedAt = now;
    }

    public void markSucceeded(String providerReference, Instant now) {
        if (status == PaymentStatus.SUCCEEDED) {
            return;
        }
        if (status != PaymentStatus.PENDING) {
            throw new PaymentDomainException("Cannot mark payment as succeeded in status " + status);
        }
        this.status = PaymentStatus.SUCCEEDED;
        this.providerReference = providerReference;
        this.updatedAt = now;
    }

    public void markFailed(Instant now) {
        if (status == PaymentStatus.FAILED) {
            return;
        }
        if (status != PaymentStatus.PENDING) {
            throw new PaymentDomainException("Cannot mark payment as failed in status " + status);
        }
        this.status = PaymentStatus.FAILED;
        this.updatedAt = now;
    }

    public void markExpired(Instant now) {
        if (status == PaymentStatus.EXPIRED) {
            return;
        }
        if (status != PaymentStatus.PENDING) {
            throw new PaymentDomainException("Cannot expire a payment in status " + status);
        }
        this.status = PaymentStatus.EXPIRED;
        this.updatedAt = now;
    }

    public boolean isOwnedBy(UUID candidateCustomerId) {
        return customerId.equals(candidateCustomerId);
    }

    public boolean isPending() {
        return status == PaymentStatus.PENDING;
    }

    public boolean isSucceeded() {
        return status == PaymentStatus.SUCCEEDED;
    }

    public UUID getId() {
        return id;
    }

    public UUID getBookingId() {
        return bookingId;
    }

    public UUID getCustomerId() {
        return customerId;
    }

    public long getAmount() {
        return amount;
    }

    public String getCurrency() {
        return currency;
    }

    public PaymentStatus getStatus() {
        return status;
    }

    public String getProvider() {
        return provider;
    }

    public String getProviderReference() {
        return providerReference;
    }

    public String getCheckoutUrl() {
        return checkoutUrl;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
