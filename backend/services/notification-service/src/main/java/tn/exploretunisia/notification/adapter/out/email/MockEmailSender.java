package tn.exploretunisia.notification.adapter.out.email;

import tn.exploretunisia.notification.application.EmailSender;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Mock email sender for development/testing. Logs instead of sending real emails.
 */
@Component
@ConditionalOnProperty(name = "etx.email.enabled", havingValue = "false", matchIfMissing = true)
public class MockEmailSender implements EmailSender {

    private static final Logger log = LoggerFactory.getLogger(MockEmailSender.class);

    @Override
    public void send(String to, String subject, String body) {
        log.info("MOCK EMAIL - To: {}, Subject: {}, Body length: {} chars", to, subject, body.length());
        log.debug("MOCK EMAIL BODY:\n{}", body);
    }
}
