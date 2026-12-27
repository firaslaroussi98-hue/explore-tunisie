package tn.exploretunisia.notification.domain;

import tn.exploretunisia.commons.error.DomainException;

/**
 * Domain-level validation errors in notification logic.
 */
public class NotificationDomainException extends DomainException {

    public NotificationDomainException(String message) {
        super("NOTIFICATION_RULE_VIOLATION", message);
    }

    public NotificationDomainException(String code, String message) {
        super(code, message);
    }

    public NotificationDomainException(String message, Throwable cause) {
        super("NOTIFICATION_RULE_VIOLATION", message, cause);
    }
}
