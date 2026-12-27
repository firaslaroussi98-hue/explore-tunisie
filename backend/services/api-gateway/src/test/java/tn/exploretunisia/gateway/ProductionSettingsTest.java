package tn.exploretunisia.gateway;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.context.support.GenericApplicationContext;
import tn.exploretunisia.production.ProductionSettings;

import static org.assertj.core.api.Assertions.assertThat;

/** With the real application.yml, so a renamed setting is noticed. */
class ProductionSettingsTest {

    @Test
    void productionRefusesTheValuesFromDevelopment() {
        try (var context = new GenericApplicationContext()) {
            new ConfigDataApplicationContextInitializer().initialize(context);
            assertThat(ProductionSettings.problems(context.getEnvironment()))
                    .containsKeys("spring.data.redis.password", "spring.security.oauth2.client.registration.keycloak.client-secret", "etx.keycloak.public-url", "etx.routes.web");
        }
    }
}
