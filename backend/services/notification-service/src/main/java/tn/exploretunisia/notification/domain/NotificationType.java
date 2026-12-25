package tn.exploretunisia.notification.domain;

/**
 * Types of notifications the system can send.
 */
public enum NotificationType {
    BOOKING_CONFIRMED,
    PAYMENT_SUCCEEDED,
    PAYMENT_FAILED,
    BOOKING_CANCELLED,
    REFUND_COMPLETED,
    REVIEW_REMINDER
}
