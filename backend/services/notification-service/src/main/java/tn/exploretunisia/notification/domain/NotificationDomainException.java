package tn.exploretunisia.notification.domain;

/**
 * Domain-level validation errors in notification logic.
 */
public class NotificationDomainException extends RuntimeException {

    public NotificationDomainException(String message) {
        super(message);
    }

    public NotificationDomainException(String message, Throwable cause) {
        super(message, cause);
    }
}
