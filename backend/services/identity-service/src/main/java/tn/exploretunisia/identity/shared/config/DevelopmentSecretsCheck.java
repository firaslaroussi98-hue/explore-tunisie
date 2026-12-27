package tn.exploretunisia.identity.shared.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.stream.Stream;

/** The development secrets are public in Git, and one of them can change every user. */
@Component
@Profile("prod")
class DevelopmentSecretsCheck {

    DevelopmentSecretsCheck(@Value("${etx.keycloak.client-secret}") String keycloak,
                            @Value("${etx.obligations.client-secret}") String accounts,
                            @Value("${etx.storage.secret-key}") String storage) {
        if (Stream.of(keycloak, accounts, storage).anyMatch(secret -> secret.isBlank() || secret.startsWith("dev-only-"))) {
            throw new IllegalStateException(
                    "Set KEYCLOAK_IDENTITY_SECRET, KEYCLOAK_ACCOUNTS_SECRET and STORAGE_SECRET_KEY: production refuses the development values");
        }
    }
}
