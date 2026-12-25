package tn.exploretunisia.notification.application;

import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Resolves user email addresses. In production, this would call the identity service.
 * For now, we use a mock implementation.
 */
@Component
public class UserEmailResolver {

    public String resolveEmail(UUID userId) {
        // TODO: Call identity-service to get user email
        // For now, return a mock email
        return "user+" + userId.toString().substring(0, 8) + "@exploretunisia.tn";
    }
}
