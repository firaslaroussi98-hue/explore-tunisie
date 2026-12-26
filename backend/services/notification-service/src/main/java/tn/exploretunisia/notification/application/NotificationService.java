package tn.exploretunisia.notification.application;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.exploretunisia.commons.error.ResourceNotFoundException;
import tn.exploretunisia.commons.event.ProcessedEvents;
import tn.exploretunisia.notification.domain.Notification;
import tn.exploretunisia.notification.domain.NotificationChannel;
import tn.exploretunisia.notification.domain.NotificationStatus;
import tn.exploretunisia.notification.domain.NotificationType;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Notification use cases. Handles notification creation, delivery, retries and user queries.
 */
@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    private final NotificationRepository notifications;
    private final EmailSender emailSender;
    private final EmailTemplateEngine templateEngine;
    private final UserEmailResolver userEmailResolver;
    private final ProcessedEvents processed;
    private final Clock clock;
    private final int maxRetries;
    private final Duration baseRetryDelay;

    public NotificationService(NotificationRepository notifications,
                               EmailSender emailSender,
                               EmailTemplateEngine templateEngine,
                               UserEmailResolver userEmailResolver,
                               ProcessedEvents processed,
                               Clock clock,
                               @Value("${etx.notification.max-retries:3}") int maxRetries,
                               @Value("${etx.notification.base-retry-delay:PT5M}") Duration baseRetryDelay) {
        this.notifications = notifications;
        this.emailSender = emailSender;
        this.templateEngine = templateEngine;
        this.userEmailResolver = userEmailResolver;
        this.processed = processed;
        this.clock = clock;
        this.maxRetries = maxRetries;
        this.baseRetryDelay = baseRetryDelay;
    }

    /** One event tells the traveler something once, however often Kafka delivers it. */
    @Transactional
    public void createNotification(UUID eventId, UUID recipientId, NotificationType type, Map<String, String> templateData) {
        if (!processed.isNew(eventId)) {
            return;
        }
        Instant now = Instant.now(clock);

        String body = templateEngine.render(type, templateData);
        String subject = deriveSubject(type);

        // Create both EMAIL and IN_APP notifications
        Notification emailNotification = Notification.create(
                recipientId, type, NotificationChannel.EMAIL, subject, body, now);
        Notification inAppNotification = Notification.create(
                recipientId, type, NotificationChannel.IN_APP, subject, body, now);

        notifications.save(emailNotification);
        notifications.save(inAppNotification);

        log.info("Created notifications for recipient {} type {}: email={}, in-app={}",
                recipientId, type, emailNotification.getId(), inAppNotification.getId());

        // Attempt to send email immediately
        sendNotification(emailNotification.getId());
    }

    @Transactional
    public void sendNotification(UUID notificationId) {
        Notification notification = notifications.findById(notificationId).orElse(null);
        if (notification == null) {
            log.warn("Notification {} not found for sending", notificationId);
            return;
        }

        if (!notification.isPending()) {
            log.debug("Notification {} is not pending (status: {}), skipping", notificationId, notification.getStatus());
            return;
        }

        if (notification.getChannel() == NotificationChannel.IN_APP) {
            // In-app notifications are just stored, mark as sent
            notification.markSent(Instant.now(clock));
            notifications.save(notification);
            return;
        }

        // Send EMAIL notification
        try {
            String recipientEmail = userEmailResolver.resolveEmail(notification.getRecipientId());
            emailSender.send(recipientEmail, notification.getSubject(), notification.getBody());
            notification.markSent(Instant.now(clock));
            notifications.save(notification);
            log.info("Sent notification {}", notificationId);
        } catch (EmailSendException e) {
            handleSendFailure(notification, e.getMessage());
        } catch (Exception e) {
            handleSendFailure(notification, "Unexpected error: " + e.getMessage());
        }
    }

    @Transactional
    public int retryFailed() {
        Instant now = Instant.now(clock);
        List<Notification> retriable = notifications.findRetriableNotifications(
                List.of(NotificationStatus.PENDING, NotificationStatus.RETRYING),
                now,
                PageRequest.of(0, 100));

        int retried = 0;
        for (Notification notification : retriable) {
            sendNotification(notification.getId());
            retried++;
        }

        log.info("Retried {} failed notifications", retried);
        return retried;
    }

    @Transactional(readOnly = true)
    public Page<Notification> getUserNotifications(UUID userId, Pageable pageable) {
        return notifications.findByRecipientIdAndChannelOrderByCreatedAtDesc(userId, NotificationChannel.IN_APP, pageable);
    }

    @Transactional(readOnly = true)
    public Notification getForUser(UUID notificationId, UUID userId) {
        return notifications.findById(notificationId)
                .filter(notification -> notification.isOwnedBy(userId))
                .orElseThrow(() -> new ResourceNotFoundException("Notification", notificationId));
    }

    @Transactional
    public void markAsRead(UUID notificationId, UUID userId) {
        Notification notification = getForUser(notificationId, userId);
        notification.markRead(Instant.now(clock));
        notifications.save(notification);
        log.debug("Marked notification {} as read by user {}", notificationId, userId);
    }

    @Transactional
    public int cleanupOld(Duration retentionPeriod) {
        Instant cutoff = Instant.now(clock).minus(retentionPeriod);
        List<Notification> old = notifications.findOldNotifications(cutoff, PageRequest.of(0, 1000));
        int deleted = old.size();
        notifications.deleteAll(old);
        log.info("Deleted {} notifications older than {}", deleted, cutoff);
        return deleted;
    }

    private void handleSendFailure(Notification notification, String reason) {
        Instant now = Instant.now(clock);
        Instant nextRetry = notification.getRetryCount() < maxRetries
                ? now.plus(baseRetryDelay.multipliedBy((long) Math.pow(2, notification.getRetryCount())))
                : null;

        notification.markFailed(reason, nextRetry, now);
        notifications.save(notification);

        if (nextRetry != null) {
            log.warn("Notification {} failed (attempt {}), will retry at {}: {}",
                    notification.getId(), notification.getRetryCount(), nextRetry, reason);
        } else {
            log.error("Notification {} permanently failed after {} attempts: {}",
                    notification.getId(), notification.getRetryCount(), reason);
        }
    }

    private String deriveSubject(NotificationType type) {
        return switch (type) {
            case BOOKING_CONFIRMED -> "Booking Confirmed - Explore Tunisia";
            case PAYMENT_SUCCEEDED -> "Payment Successful - Explore Tunisia";
            case PAYMENT_FAILED -> "Payment Failed - Explore Tunisia";
            case BOOKING_CANCELLED -> "Booking Cancelled - Explore Tunisia";
            case REFUND_COMPLETED -> "Refund Completed - Explore Tunisia";
            case REVIEW_REMINDER -> "Leave a Review - Explore Tunisia";
        };
    }
}
