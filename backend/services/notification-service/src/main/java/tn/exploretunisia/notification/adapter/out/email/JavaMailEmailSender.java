package tn.exploretunisia.notification.adapter.out.email;

import tn.exploretunisia.notification.application.EmailSendException;
import tn.exploretunisia.notification.application.EmailSender;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

/**
 * Email sender implementation using JavaMailSender (SMTP).
 */
@Component
@ConditionalOnProperty(name = "etx.email.enabled", havingValue = "true")
public class JavaMailEmailSender implements EmailSender {

    private final JavaMailSender mailSender;
    private final String fromAddress;

    public JavaMailEmailSender(JavaMailSender mailSender,
                               @org.springframework.beans.factory.annotation.Value("${etx.email.from}") String fromAddress) {
        this.mailSender = mailSender;
        this.fromAddress = fromAddress;
    }

    @Override
    public void send(String to, String subject, String body) {
        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(fromAddress);
            message.setTo(to);
            message.setSubject(subject);
            message.setText(body);
            mailSender.send(message);
        } catch (MailException e) {
            // The message of the mail server often repeats the address, which is never logged.
            throw new EmailSendException("Mail server error: " + e.getClass().getSimpleName(), e);
        }
    }
}
