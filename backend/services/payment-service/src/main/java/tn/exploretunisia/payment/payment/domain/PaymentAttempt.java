package tn.exploretunisia.payment.payment.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/** One try to pay with a payment company. It is saved before the company hears of it. */
@Entity
@Table(name = "payment_attempt")
public class PaymentAttempt {

    public enum AttemptStatus {
        /** Saved; the company was not asked yet, or is being asked. */
        CREATED,
        /** The traveler has the link of the company's page. */
        REDIRECTED,
        SUCCEEDED,
        FAILED,
        EXPIRED,
        /** The company did not answer, or its answer does not fit. Never treated as failed. */
        UNKNOWN
    }

    public static final String NO_ANSWER = "NO_ANSWER";
    public static final String DOES_NOT_MATCH = "DOES_NOT_MATCH";
    /** Asking a company to start takes seconds. After this time the program was stopped in between. */
    private static final Duration STARTING = Duration.ofMinutes(2);

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "payment_id", nullable = false, updatable = false)
    private UUID paymentId;

    @Column(name = "provider", nullable = false, length = 32, updatable = false)
    private String provider;

    @Column(name = "provider_reference", length = 255)
    private String providerReference;

    @Column(name = "checkout_url", length = 1024)
    private String checkoutUrl;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    private AttemptStatus status;

    @Column(name = "error_code", length = 64)
    private String errorCode;

    @Column(name = "error_message", length = 512)
    private String errorMessage;

    @Column(name = "expires_at", nullable = false, updatable = false)
    private Instant expiresAt;

    @Column(name = "next_check_at")
    private Instant nextCheckAt;

    @Column(name = "last_checked_at")
    private Instant lastCheckedAt;

    @Column(name = "checks", nullable = false)
    private int checks;

    @Column(name = "attention_since")
    private Instant attentionSince;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    protected PaymentAttempt() {
        // for JPA
    }

    public static PaymentAttempt create(UUID paymentId, String provider, Instant expiresAt, Instant now) {
        PaymentAttempt attempt = new PaymentAttempt();
        attempt.id = UUID.randomUUID();
        attempt.paymentId = Objects.requireNonNull(paymentId);
        attempt.provider = Objects.requireNonNull(provider);
        attempt.status = AttemptStatus.CREATED;
        attempt.expiresAt = Objects.requireNonNull(expiresAt);
        attempt.nextCheckAt = now.plus(STARTING);
        attempt.createdAt = now;
        attempt.updatedAt = now;
        return attempt;
    }

    /** The company's message can be faster than its answer to us, so a state that is already clear stays. */
    public void redirected(String reference, String url, Instant now) {
        providerReference = reference;
        checkoutUrl = url;
        if (status == AttemptStatus.CREATED || status == AttemptStatus.UNKNOWN && !needsStaff()) {
            status = AttemptStatus.REDIRECTED;
            errorCode = null;
            nextCheckAt = now.plus(pause());
        }
        updatedAt = now;
    }

    public void unknown(String code, String message, Instant now) {
        status = AttemptStatus.UNKNOWN;
        errorCode = code;
        errorMessage = message == null || message.length() <= 512 ? message : message.substring(0, 512);
        nextCheckAt = now.plus(pause());
        updatedAt = now;
    }

    /** Money may have come, but not as agreed. Only a person can clear this. */
    public void doesNotMatch(String message, Instant now) {
        unknown(DOES_NOT_MATCH, message, now);
        nextCheckAt = null;
        attention(now);
    }

    /** A message named the attempt whose reference we never received. */
    public void learnReference(String reference) {
        if (providerReference == null) {
            providerReference = reference;
        }
    }

    public void askNow(Instant now) {
        if (status != AttemptStatus.SUCCEEDED) {
            nextCheckAt = now;
        }
    }

    /** Counts a question before it is asked, so two threads do not ask the same one. */
    public void asking(Instant now) {
        checks++;
        lastCheckedAt = now;
        nextCheckAt = now.plus(pause());
        updatedAt = now;
    }

    public void attention(Instant now) {
        if (attentionSince == null) {
            attentionSince = now;
        }
    }

    /** The company says its page is closed. Should it be wrong, one more question finds the money. */
    public void askOnceMore(Instant when) {
        nextCheckAt = when;
    }

    public void stopAsking() {
        nextCheckAt = null;
    }

    /** Money is the strongest fact: it also counts after an attempt was believed failed or over. */
    public void end(AttemptStatus end, String code, Instant now) {
        if (status == AttemptStatus.SUCCEEDED) {
            throw PaymentDomainException.attemptIsClear(status);
        }
        status = end;
        errorCode = code;
        nextCheckAt = null;
        attentionSince = null;
        updatedAt = now;
    }

    public void closeByStaff(Instant now) {
        if (attentionSince == null) {
            throw PaymentDomainException.attemptIsClear(status);
        }
        end(AttemptStatus.FAILED, "CLOSED_BY_STAFF", now);
    }

    /** 1, 2, 4... minutes, one hour at most: companies block those who ask too often. */
    private Duration pause() {
        return Duration.ofMinutes(Math.min(60, 1L << Math.min(checks, 6)));
    }

    public boolean isUnresolved() {
        return status == AttemptStatus.CREATED || status == AttemptStatus.REDIRECTED || status == AttemptStatus.UNKNOWN;
    }

    public boolean needsStaff() {
        return attentionSince != null;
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

    public String getCheckoutUrl() {
        return checkoutUrl;
    }

    public AttemptStatus getStatus() {
        return status;
    }

    public String getErrorCode() {
        return errorCode;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public Instant getNextCheckAt() {
        return nextCheckAt;
    }

    public Instant getLastCheckedAt() {
        return lastCheckedAt;
    }

    public Instant getAttentionSince() {
        return attentionSince;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
