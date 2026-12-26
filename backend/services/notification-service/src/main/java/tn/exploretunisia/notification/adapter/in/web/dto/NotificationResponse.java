package tn.exploretunisia.notification.adapter.in.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import tn.exploretunisia.notification.domain.Notification;
import tn.exploretunisia.notification.domain.NotificationDetails;
import tn.exploretunisia.notification.domain.NotificationType;

import java.time.Instant;
import java.util.UUID;

@Schema(description = "What happened. The page writes the text in its own language.")
public record NotificationResponse(UUID id, NotificationType type, NotificationDetails details, boolean isRead,
                                   Instant createdAt) {

    public static NotificationResponse from(Notification notification) {
        return new NotificationResponse(notification.getId(), notification.getType(), notification.getDetails(),
                notification.getReadAt() != null, notification.getCreatedAt());
    }
}
