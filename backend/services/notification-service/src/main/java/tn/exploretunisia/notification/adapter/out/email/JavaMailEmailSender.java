package tn.exploretunisia.notification.adapter.out.email;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;
import tn.exploretunisia.notification.application.Email;
import tn.exploretunisia.notification.application.EmailSendException;
import tn.exploretunisia.notification.application.EmailSender;

/** Sends over SMTP. The time limits are in application.yml. */
@Component
@ConditionalOnProperty(name = "etx.email.enabled", havingValue = "true")
public class JavaMailEmailSender implements EmailSender {

    private final JavaMailSender mailSender;
    private final String fromAddress;

    public JavaMailEmailSender(JavaMailSender mailSender, @Value("${etx.email.from}") String fromAddress) {
        this.mailSender = mailSender;
        this.fromAddress = fromAddress;
    }

    @Override
    public void send(String to, Email email) {
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setFrom(fromAddress);
            helper.setTo(to);
            helper.setSubject(email.subject());
            helper.setText(email.text(), email.html());
            // Nobody wants the automatic answer of someone on holiday.
            message.setHeader("Auto-Submitted", "auto-generated");
            mailSender.send(message);
        } catch (MailException | MessagingException e) {
            // The message of the mail server often repeats the address, which is never logged.
            throw new EmailSendException("Mail server error: " + e.getClass().getSimpleName());
        }
    }
}
