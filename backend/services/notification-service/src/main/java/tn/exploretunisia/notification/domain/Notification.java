package tn.exploretunisia.notification.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/** One message to one person, on one channel, with its delivery. */
@Entity
@Table(name = "notification")
public class Notification {

    private static final Duration FIRST_WAIT = Duration.ofMinutes(1);
    private static final Duration LONGEST_WAIT = Duration.ofHours(1);

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "recipient_id", nullable = false, updatable = false)
    private UUID recipientId;

    @Enumerated(EnumType.STRING)
    @Column(name = "audience", nullable = false, length = 16, updatable = false)
    private Audience audience;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, length = 32, updatable = false)
    private NotificationType type;

    @Enumerated(EnumType.STRING)
    @Column(name = "channel", nullable = false, length = 16)
    private NotificationChannel channel;

    /** Of the email. Empty: the language of the person's account. */
    @Column(name = "language", length = 2, updatable = false)
    private String language;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "details", nullable = false, updatable = false)
    private NotificationDetails details;

    /** The email as it was sent. */
    @Column(name = "subject")
    private String subject;

    @Column(name = "body", columnDefinition = "TEXT")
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

    /** After this moment the email is old news. */
    @Column(name = "send_until")
    private Instant sendUntil;

    @Column(name = "read_at")
    private Instant readAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Notification() {
        // for JPA
    }

    public static Notification inApp(UUID recipientId, NotificationType type, NotificationDetails details, Instant now) {
        Notification notification = create(recipientId, type, NotificationChannel.IN_APP, details, now);
        notification.status = NotificationStatus.SENT; // storing it is the delivery
        notification.sentAt = now;
        return notification;
    }

    public static Notification email(UUID recipientId, NotificationType type, String language, NotificationDetails details,
                                     Instant sendUntil, Instant now) {
        Notification notification = create(recipientId, type, NotificationChannel.EMAIL, details, now);
        notification.language = language;
        notification.sendUntil = Objects.requireNonNull(sendUntil);
        notification.status = NotificationStatus.PENDING;
        return notification;
    }

    private static Notification create(UUID recipientId, NotificationType type, NotificationChannel channel,
                                       NotificationDetails details, Instant now) {
        Notification notification = new Notification();
        notification.id = UUID.randomUUID();
        notification.recipientId = Objects.requireNonNull(recipientId);
        notification.type = Objects.requireNonNull(type);
        notification.audience = type.audience();
        notification.channel = channel;
        notification.details = Objects.requireNonNull(details);
        notification.createdAt = now;
        notification.updatedAt = now;
        return notification;
    }

    /**
     * Somebody is about to send it. If that program dies, the email is free again after the lease; it may then arrive
     * twice, but it is never lost.
     */
    public void claim(Duration lease, Instant now) {
        requireWaiting();
        this.status = NotificationStatus.RETRYING;
        this.retryCount++;
        this.nextRetryAt = now.plus(lease);
        this.updatedAt = now;
    }

    public void markSent(String subject, String body, Instant now) {
        if (this.status == NotificationStatus.SENT) {
            return; // idempotent
        }
        this.status = NotificationStatus.SENT;
        this.subject = subject;
        this.body = body;
        this.sentAt = now;
        this.failureReason = null;
        this.nextRetryAt = null;
        this.updatedAt = now;
    }

    /** Waits 1, 2, 4 minutes and so on, an hour at most, until it is old news. */
    public void retryLater(String reason, Instant now) {
        requireWaiting();
        Duration wait = FIRST_WAIT.multipliedBy(1L << Math.min(Math.max(retryCount - 1, 0), 10));
        Instant next = now.plus(wait.compareTo(LONGEST_WAIT) > 0 ? LONGEST_WAIT : wait);
        if (next.isAfter(sendUntil)) {
            giveUp(reason, now);
            return;
        }
        this.failureReason = reason;
        this.nextRetryAt = next;
        this.updatedAt = now;
    }

    public void giveUp(String reason, Instant now) {
        end(NotificationStatus.FAILED, reason, now);
    }

    public void skip(String reason, Instant now) {
        end(NotificationStatus.SKIPPED, reason, now);
    }

    /** Somebody repaired the reason. What announces an outing is only worth sending before it starts. */
    public void sendAgain(Duration newsFor, Instant now) {
        if (status != NotificationStatus.FAILED) {
            throw new NotificationDomainException("EMAIL_NOT_FAILED", "This email is " + status);
        }
        Instant until = now.plus(newsFor);
        boolean announces = type == NotificationType.BOOKING_CONFIRMED || type == NotificationType.PROVIDER_BOOKING_CONFIRMED
                || type == NotificationType.BOOKING_REMINDER;
        if (announces && details.startAt() != null && (type == NotificationType.BOOKING_REMINDER || details.startAt().isBefore(until))) {
            until = details.startAt();
        }
        if (!now.isBefore(until)) {
            throw new NotificationDomainException("EMAIL_TOO_OLD", "The outing has started");
        }
        this.status = NotificationStatus.PENDING;
        this.sendUntil = until;
        this.retryCount = 0;
        this.nextRetryAt = now;
        this.failureReason = null;
        this.updatedAt = now;
    }

    private void end(NotificationStatus end, String reason, Instant now) {
        requireWaiting();
        this.status = end;
        this.failureReason = reason;
        this.nextRetryAt = null;
        this.updatedAt = now;
    }

    private void requireWaiting() {
        if (!isPending()) {
            throw new NotificationDomainException("This message is already " + status);
        }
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

    public Audience getAudience() {
        return audience;
    }

    public NotificationType getType() {
        return type;
    }

    public NotificationChannel getChannel() {
        return channel;
    }

    public String getLanguage() {
        return language;
    }

    public NotificationDetails getDetails() {
        return details;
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

    public Instant getSendUntil() {
        return sendUntil;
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
