package tn.exploretunisia.notification.shared.config;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;

/** With the real application.yml, so a renamed setting is noticed. */
class DevelopmentSecretsCheckTest {

    private final ApplicationContextRunner context = new ApplicationContextRunner()
            .withInitializer(new ConfigDataApplicationContextInitializer())
            .withUserConfiguration(DevelopmentSecretsCheck.class);

    @Test
    void productionNeedsItsOwnSecret() {
        var production = context.withSystemProperties("spring.profiles.active=prod");
        production.run(started -> assertThat(started).hasFailed());
        production.withSystemProperties("KEYCLOAK_NOTIFICATION_SECRET=a").run(started -> assertThat(started).hasNotFailed());
    }

    @Test
    void developmentStartsWithoutSettings() {
        context.run(started -> assertThat(started).hasNotFailed());
    }
}
