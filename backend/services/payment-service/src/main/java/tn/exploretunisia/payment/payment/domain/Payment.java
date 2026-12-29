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
 * What a booking costs and whether it was paid. It can be tried several times ({@link PaymentAttempt}). Its state is
 * not the state of the booking: money can come after the booking has ended.
 */
@Entity
@Table(name = "payment")
public class Payment {

    public enum PaymentStatus {
        PENDING,
        SUCCEEDED,
        /** The places are not held any more. Money that still comes makes it SUCCEEDED. */
        EXPIRED,
        /** The booking was given up. Money that still comes makes it SUCCEEDED. */
        CANCELLED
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

    /** The attempt that pays for the booking. Any other one that succeeds is given back. */
    @Column(name = "succeeded_attempt_id")
    private UUID succeededAttemptId;

    @Column(name = "expires_at")
    private Instant expiresAt;

    /** The share of the site, as it was when the booking was made. */
    @Column(name = "commission_percent", nullable = false, updatable = false)
    private int commissionPercent;

    /** What a hotel gets out of that share when its link brought the booking. Also of the day of the booking. */
    @Column(name = "partner_percent", nullable = false, updatable = false)
    private int partnerPercent;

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

    public static Payment forBooking(UUID bookingId, UUID customerId, long amount, String currency, Instant expiresAt,
                                     int commissionPercent, int partnerPercent, Instant now) {
        if (amount <= 0) {
            throw new IllegalArgumentException("A payment must be positive");
        }
        Payment payment = new Payment();
        payment.id = UUID.randomUUID();
        payment.bookingId = Objects.requireNonNull(bookingId, "bookingId");
        payment.customerId = Objects.requireNonNull(customerId, "customerId");
        payment.amount = amount;
        payment.currency = Objects.requireNonNull(currency, "currency");
        payment.status = PaymentStatus.PENDING;
        payment.expiresAt = Objects.requireNonNull(expiresAt, "expiresAt");
        payment.commissionPercent = commissionPercent;
        payment.partnerPercent = partnerPercent;
        payment.createdAt = now;
        payment.updatedAt = now;
        return payment;
    }

    public boolean isOpen(Instant now) {
        return status == PaymentStatus.PENDING && expiresAt.isAfter(now);
    }

    public void requireOpen(Instant now) {
        if (!isOpen(now)) {
            throw PaymentDomainException.notOpen(status);
        }
    }

    /** @return false when another attempt had already paid */
    public boolean paidBy(UUID attemptId, Instant now) {
        if (status == PaymentStatus.SUCCEEDED) {
            return false;
        }
        status = PaymentStatus.SUCCEEDED;
        succeededAttemptId = attemptId;
        updatedAt = now;
        return true;
    }

    /** @return false when it was not waiting any more */
    public boolean end(PaymentStatus end, Instant now) {
        if (status != PaymentStatus.PENDING) {
            return false;
        }
        status = end;
        updatedAt = now;
        return true;
    }

    /** A refund changed: the version grows, so the events of a payment stay in order. */
    public void touch(Instant now) {
        updatedAt = now;
    }

    public boolean isOwnedBy(UUID customer) {
        return customerId.equals(customer);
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

    public int getCommissionPercent() {
        return commissionPercent;
    }

    public int getPartnerPercent() {
        return partnerPercent;
    }

    public String getCurrency() {
        return currency;
    }

    public PaymentStatus getStatus() {
        return status;
    }

    public UUID getSucceededAttemptId() {
        return succeededAttemptId;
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

    public long getVersion() {
        return version;
    }
}
