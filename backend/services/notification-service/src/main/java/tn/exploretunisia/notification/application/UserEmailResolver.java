package tn.exploretunisia.notification.application;

import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Not implemented until milestone 8 (identity-service has no internal contact endpoint yet).
 * It fails so the email is recorded as undelivered; it must never invent an address.
 */
@Component
public class UserEmailResolver {

    public String resolveEmail(UUID userId) {
        throw new EmailSendException("Recipient email lookup is not implemented yet");
    }
}
