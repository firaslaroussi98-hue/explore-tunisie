package tn.exploretunisia.notification.shared.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/** The development secret is public in Git, and it can read the address of every user. */
@Component
@Profile("prod")
class DevelopmentSecretsCheck {

    DevelopmentSecretsCheck(@Value("${etx.identity.client-secret}") String secret) {
        if (secret.isBlank() || secret.startsWith("dev-only-")) {
            throw new IllegalStateException(
                    "Set KEYCLOAK_NOTIFICATION_SECRET: production refuses the development value");
        }
    }
}
