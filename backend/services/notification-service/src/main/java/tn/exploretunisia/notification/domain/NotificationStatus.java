package tn.exploretunisia.notification.domain;

/**
 * Status of a notification delivery.
 */
public enum NotificationStatus {
    PENDING,
    SENT,
    FAILED,
    RETRYING
}
