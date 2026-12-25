package tn.exploretunisia.notification.adapter.out.email;

/**
 * Port for sending emails to recipients.
 */
public interface EmailSender {

    /**
     * Send an email.
     *
     * @param to recipient email address
     * @param subject email subject
     * @param body email body (plain text)
     * @throws EmailSendException if delivery fails
     */
    void send(String to, String subject, String body);
}
