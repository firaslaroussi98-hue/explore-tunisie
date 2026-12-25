package tn.exploretunisia.notification.adapter.in.web.dto;

import tn.exploretunisia.notification.domain.Notification;
import tn.exploretunisia.notification.domain.NotificationChannel;
import tn.exploretunisia.notification.domain.NotificationStatus;
import tn.exploretunisia.notification.domain.NotificationType;

import java.time.Instant;
import java.util.UUID;

public record NotificationResponse(
        UUID id,
        NotificationType type,
        NotificationChannel channel,
        String subject,
        String body,
        NotificationStatus status,
        Instant sentAt,
        String failureReason,
        Instant readAt,
        Instant createdAt
) {

    public static NotificationResponse from(Notification notification) {
        return new NotificationResponse(
                notification.getId(),
                notification.getType(),
                notification.getChannel(),
                notification.getSubject(),
                notification.getBody(),
                notification.getStatus(),
                notification.getSentAt(),
                notification.getFailureReason(),
                notification.getReadAt(),
                notification.getCreatedAt()
        );
    }
}
