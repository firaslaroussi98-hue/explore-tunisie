package tn.exploretunisia.notification.adapter.in.web.dto;

import tn.exploretunisia.notification.domain.Notification;
import tn.exploretunisia.notification.domain.NotificationChannel;
import tn.exploretunisia.notification.domain.NotificationStatus;
import tn.exploretunisia.notification.domain.NotificationType;

import java.time.Instant;
import java.util.UUID;

/**
 * Lightweight summary for notification lists (in-app notifications).
 */
public record NotificationSummaryResponse(
        UUID id,
        NotificationType type,
        String subject,
        NotificationStatus status,
        boolean isRead,
        Instant createdAt
) {

    public static NotificationSummaryResponse from(Notification notification) {
        return new NotificationSummaryResponse(
                notification.getId(),
                notification.getType(),
                notification.getSubject(),
                notification.getStatus(),
                notification.getReadAt() != null,
                notification.getCreatedAt()
        );
    }
}
