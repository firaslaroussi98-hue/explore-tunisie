package tn.exploretunisia.notification.application;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tn.exploretunisia.commons.error.ResourceNotFoundException;
import tn.exploretunisia.notification.domain.Audience;
import tn.exploretunisia.notification.domain.Notification;
import tn.exploretunisia.notification.domain.NotificationChannel;
import tn.exploretunisia.notification.domain.NotificationDetails;
import tn.exploretunisia.notification.domain.NotificationType;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

/** Stores messages and shows people their own. {@link EmailDelivery} sends the emails later, outside any transaction. */
@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    private final NotificationRepository notifications;
    private final Copies copies;
    private final Clock clock;
    private final boolean emailEnabled;

    public NotificationService(NotificationRepository notifications, Copies copies, Clock clock,
                               @Value("${etx.email.enabled}") boolean emailEnabled) {
        this.notifications = notifications;
        this.copies = copies;
        this.clock = clock;
        this.emailEnabled = emailEnabled;
    }

    /**
     * @param language of the email; empty for the language of the person's account
     * @param until    after this moment the message is old news: nothing is stored or sent
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void tell(UUID recipient, NotificationType type, String language, NotificationDetails details, Instant until) {
        Instant now = Instant.now(clock);
        if (now.isAfter(until)) {
            log.info("A message {} is too old to be told", type);
            return;
        }
        if (copies.isClosed(recipient)) {
            return; // nobody could read it, and they asked to be left alone
        }
        notifications.save(Notification.inApp(recipient, type, details, now));
        if (type.isEmailed()) {
            saveEmail(recipient, type, language, details, until, now);
        }
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void tellStaff(UUID member, NotificationType type, NotificationDetails details, Instant until) {
        saveEmail(member, type, null, details, until, Instant.now(clock));
    }

    private void saveEmail(UUID recipient, NotificationType type, String language, NotificationDetails details, Instant until, Instant now) {
        Notification email = Notification.email(recipient, type, language, details, until, now);
        if (!emailEnabled) {
            email.skip("Emails are switched off", now);
        }
        notifications.save(email);
    }

    /** One last email; what was still waiting is not sent any more. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void sayGoodbye(UUID user, String language, NotificationDetails details, Instant until) {
        Instant now = Instant.now(clock);
        notifications.skipWaiting(user, "The account was closed", now);
        if (now.isBefore(until)) {
            saveEmail(user, NotificationType.ACCOUNT_CLOSED, language, details, until, now);
        }
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void forget(UUID user) {
        notifications.deleteOf(user);
    }

    @Transactional(readOnly = true)
    public Page<Notification> getUserNotifications(UUID userId, Audience audience, Pageable pageable) {
        return notifications.findByRecipientIdAndAudienceAndChannelOrderByCreatedAtDesc(userId, audience,
                NotificationChannel.IN_APP, pageable);
    }

    @Transactional(readOnly = true)
    public long countUnread(UUID userId, Audience audience) {
        return notifications.countByRecipientIdAndAudienceAndChannelAndReadAtIsNull(userId, audience,
                NotificationChannel.IN_APP);
    }

    @Transactional(readOnly = true)
    public Notification getForUser(UUID notificationId, UUID userId) {
        return notifications.findById(notificationId)
                .filter(found -> found.isOwnedBy(userId) && found.getChannel() == NotificationChannel.IN_APP)
                .orElseThrow(() -> new ResourceNotFoundException("Notification", notificationId));
    }

    @Transactional
    public void markAsRead(UUID notificationId, UUID userId) {
        getForUser(notificationId, userId).markRead(Instant.now(clock));
    }

    @Transactional
    public int cleanupOld(Duration retentionPeriod) {
        Instant cutoff = Instant.now(clock).minus(retentionPeriod);
        copies.deleteBookingsBefore(cutoff);
        return notifications.deleteOlderThan(cutoff);
    }
}
