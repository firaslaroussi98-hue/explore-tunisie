package tn.exploretunisia.notification.domain;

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
 * Notification aggregate. Tracks delivery attempts and status.
 */
@Entity
@Table(name = "notification")
public class Notification {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "recipient_id", nullable = false, updatable = false)
    private UUID recipientId;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, length = 32, updatable = false)
    private NotificationType type;

    @Enumerated(EnumType.STRING)
    @Column(name = "channel", nullable = false, length = 16)
    private NotificationChannel channel;

    @Column(name = "subject", nullable = false, length = 255)
    private String subject;

    @Column(name = "body", nullable = false, columnDefinition = "TEXT")
    private String body;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 16)
    private NotificationStatus status;

    @Column(name = "sent_at")
    private Instant sentAt;

    @Column(name = "failure_reason", length = 512)
    private String failureReason;

    @Column(name = "retry_count", nullable = false)
    private int retryCount;

    @Column(name = "next_retry_at")
    private Instant nextRetryAt;

    @Column(name = "read_at")
    private Instant readAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Notification() {
        // for JPA
    }

    public static Notification create(UUID recipientId, NotificationType type, NotificationChannel channel,
                                      String subject, String body, Instant now) {
        Objects.requireNonNull(recipientId);
        Objects.requireNonNull(type);
        Objects.requireNonNull(channel);
        if (subject == null || subject.isBlank()) {
            throw new NotificationDomainException("subject is required");
        }
        if (body == null || body.isBlank()) {
            throw new NotificationDomainException("body is required");
        }
        Notification notification = new Notification();
        notification.id = UUID.randomUUID();
        notification.recipientId = recipientId;
        notification.type = type;
        notification.channel = channel;
        notification.subject = subject;
        notification.body = body;
        notification.status = NotificationStatus.PENDING;
        notification.retryCount = 0;
        notification.createdAt = now;
        notification.updatedAt = now;
        return notification;
    }

    public void markSent(Instant now) {
        if (this.status == NotificationStatus.SENT) {
            return; // idempotent
        }
        this.status = NotificationStatus.SENT;
        this.sentAt = now;
        this.failureReason = null;
        this.nextRetryAt = null;
        this.updatedAt = now;
    }

    public void markFailed(String reason, Instant nextRetry, Instant now) {
        this.status = nextRetry != null ? NotificationStatus.RETRYING : NotificationStatus.FAILED;
        this.failureReason = reason;
        this.retryCount++;
        this.nextRetryAt = nextRetry;
        this.updatedAt = now;
    }

    public void markRead(Instant now) {
        if (this.readAt == null) {
            this.readAt = now;
            this.updatedAt = now;
        }
    }

    public boolean isOwnedBy(UUID candidateUserId) {
        return recipientId.equals(candidateUserId);
    }

    public boolean isPending() {
        return status == NotificationStatus.PENDING || status == NotificationStatus.RETRYING;
    }

    public UUID getId() {
        return id;
    }

    public UUID getRecipientId() {
        return recipientId;
    }

    public NotificationType getType() {
        return type;
    }

    public NotificationChannel getChannel() {
        return channel;
    }

    public String getSubject() {
        return subject;
    }

    public String getBody() {
        return body;
    }

    public NotificationStatus getStatus() {
        return status;
    }

    public Instant getSentAt() {
        return sentAt;
    }

    public String getFailureReason() {
        return failureReason;
    }

    public int getRetryCount() {
        return retryCount;
    }

    public Instant getNextRetryAt() {
        return nextRetryAt;
    }

    public Instant getReadAt() {
        return readAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
