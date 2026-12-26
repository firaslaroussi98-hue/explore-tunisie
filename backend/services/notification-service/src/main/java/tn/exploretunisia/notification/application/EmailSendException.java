package tn.exploretunisia.notification.application;

/** An email could not be sent now. The message is stored and logged, so it never contains an address. */
public class EmailSendException extends RuntimeException {

    public EmailSendException(String message) {
        super(message);
    }
}
