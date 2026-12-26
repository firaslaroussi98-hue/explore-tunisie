package tn.exploretunisia.catalog.shared.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.stream.Stream;

/** The development secrets are public in Git. */
@Component
@Profile("prod")
class DevelopmentSecretsCheck {

    private static final String DEV_ONLY_IN_HEX = "6465762d6f6e6c79";

    DevelopmentSecretsCheck(@Value("${etx.storage.secret-key}") String storage,
                            @Value("${etx.images.key}") String key, @Value("${etx.images.salt}") String salt) {
        if (Stream.of(storage, key, salt).anyMatch(secret -> secret.isBlank() || secret.startsWith("dev-only-")
                || secret.startsWith(DEV_ONLY_IN_HEX))) {
            throw new IllegalStateException(
                    "Set STORAGE_SECRET_KEY, IMAGES_KEY and IMAGES_SALT: production refuses the development values");
        }
    }
}
