package tn.exploretunisia.notification.adapter.in.web.dto;

import tn.exploretunisia.notification.domain.Notification;
import tn.exploretunisia.notification.domain.NotificationType;

import java.time.Instant;
import java.util.UUID;

/** @param recipientId a number: the address and the text of the email are not needed to send it again */
public record FailedEmailResponse(UUID id, UUID recipientId, NotificationType type, String reason, int attempts, Instant createdAt) {

    public static FailedEmailResponse from(Notification email) {
        return new FailedEmailResponse(email.getId(), email.getRecipientId(), email.getType(), email.getFailureReason(),
                email.getRetryCount(), email.getCreatedAt());
    }
}
