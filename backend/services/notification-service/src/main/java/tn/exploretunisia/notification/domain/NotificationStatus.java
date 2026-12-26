package tn.exploretunisia.notification.domain;

/** How far the delivery of a message is. */
public enum NotificationStatus {
    PENDING,
    SENT,
    FAILED,
    RETRYING,
    /** Not sent on purpose: emails are switched off, or the message is no longer true. */
    SKIPPED
}
