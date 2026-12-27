package tn.exploretunisia.identity;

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
                    .containsKeys("spring.datasource.password", "etx.keycloak.client-secret", "etx.obligations.client-secret", "etx.storage.secret-key");
        }
    }
}
