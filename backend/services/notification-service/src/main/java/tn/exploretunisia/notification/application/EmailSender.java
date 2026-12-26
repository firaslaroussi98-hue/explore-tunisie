package tn.exploretunisia.notification.application;

/** Port for sending emails to recipients. */
public interface EmailSender {

    /** @throws EmailSendException if the mail server did not take it */
    void send(String to, Email email);
}
