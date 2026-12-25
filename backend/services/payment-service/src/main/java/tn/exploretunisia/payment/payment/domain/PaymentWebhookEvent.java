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
 * Idempotency and audit record for provider webhooks. The unique (provider, event_id) pair
 * prevents the same provider event from being applied twice.
 */
@Entity
@Table(name = "payment_webhook_event")
public class PaymentWebhookEvent {

    public enum ProcessingStatus {
        PROCESSED,
        DUPLICATE,
        UNMATCHED,
        REJECTED,
        FAILED
    }

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "provider", nullable = false, length = 32, updatable = false)
    private String provider;

    @Column(name = "event_id", nullable = false, length = 255, updatable = false)
    private String eventId;

    @Column(name = "event_type", nullable = false, length = 64, updatable = false)
    private String eventType;

    @Column(name = "provider_reference", length = 255)
    private String providerReference;

    @Column(name = "payload", nullable = false, columnDefinition = "text", updatable = false)
    private String payload;

    @Enumerated(EnumType.STRING)
    @Column(name = "processing_status", nullable = false, length = 32)
    private ProcessingStatus processingStatus;

    @Column(name = "message", length = 512)
    private String message;

    @Column(name = "received_at", nullable = false, updatable = false)
    private Instant receivedAt;

    @Column(name = "processed_at")
    private Instant processedAt;

    protected PaymentWebhookEvent() {
        // for JPA
    }

    public static PaymentWebhookEvent received(String provider, String eventId, String eventType,
                                               String providerReference, String payload, Instant now) {
        PaymentWebhookEvent event = new PaymentWebhookEvent();
        event.id = UUID.randomUUID();
        event.provider = Objects.requireNonNull(provider);
        event.eventId = Objects.requireNonNull(eventId);
        event.eventType = eventType;
        event.providerReference = providerReference;
        event.payload = payload;
        event.processingStatus = ProcessingStatus.PROCESSED;
        event.receivedAt = now;
        event.processedAt = now;
        return event;
    }

    public void finish(ProcessingStatus status, String message, Instant now) {
        this.processingStatus = status;
        this.message = message;
        this.processedAt = now;
    }

    public UUID getId() {
        return id;
    }

    public String getProvider() {
        return provider;
    }

    public String getEventId() {
        return eventId;
    }

    public String getEventType() {
        return eventType;
    }

    public String getProviderReference() {
        return providerReference;
    }

    public String getPayload() {
        return payload;
    }

    public ProcessingStatus getProcessingStatus() {
        return processingStatus;
    }

    public String getMessage() {
        return message;
    }

    public Instant getReceivedAt() {
        return receivedAt;
    }

    public Instant getProcessedAt() {
        return processedAt;
    }
}
