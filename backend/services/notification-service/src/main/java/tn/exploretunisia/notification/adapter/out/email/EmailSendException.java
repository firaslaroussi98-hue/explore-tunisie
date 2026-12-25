package tn.exploretunisia.notification.adapter.out.email;

/**
 * Thrown when email delivery fails.
 */
public class EmailSendException extends RuntimeException {

    public EmailSendException(String message) {
        super(message);
    }

    public EmailSendException(String message, Throwable cause) {
        super(message, cause);
    }
}
