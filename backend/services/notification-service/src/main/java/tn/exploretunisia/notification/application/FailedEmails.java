package tn.exploretunisia.notification.application;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.exploretunisia.commons.audit.AuditRecorder;
import tn.exploretunisia.commons.error.ResourceNotFoundException;
import tn.exploretunisia.notification.domain.Notification;
import tn.exploretunisia.notification.domain.NotificationChannel;
import tn.exploretunisia.notification.domain.NotificationStatus;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

/** Emails that were given up, for the administrators. Like every message they are deleted after a while. */
@Service
public class FailedEmails {

    private final NotificationRepository notifications;
    private final AuditRecorder audit;
    private final Clock clock;
    private final Duration newsFor;

    public FailedEmails(NotificationRepository notifications, AuditRecorder audit, Clock clock,
                        @Value("${etx.notification.news-for}") Duration newsFor) {
        this.notifications = notifications;
        this.audit = audit;
        this.clock = clock;
        this.newsFor = newsFor;
    }

    @Transactional(readOnly = true)
    public Page<Notification> list(Pageable pageable) {
        return notifications.findByChannelAndStatusOrderByCreatedAtDescId(NotificationChannel.EMAIL,
                NotificationStatus.FAILED, pageable);
    }

    @Transactional
    public void sendAgain(UUID id) {
        Notification email = notifications.lockById(id).filter(found -> found.getChannel() == NotificationChannel.EMAIL)
                .orElseThrow(() -> new ResourceNotFoundException("Email", id));
        email.sendAgain(newsFor, Instant.now(clock));
        audit.record("EMAIL_SENT_AGAIN", "Email", id, email.getType().name());
    }
}
