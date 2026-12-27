package tn.exploretunisia.production;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.assertThat;

class ProductionCheckTest {

    @Test
    void namesWhatIsUnsafeAndNeverShowsTheValue() {
        var problems = ProductionSettings.problems(new MockEnvironment()
                .withProperty("etx.storage.secret-key", "dev-only-storage").withProperty("etx.images.key", "6465762d6f6e6c792d78")
                .withProperty("spring.datasource.password", "booking_pw").withProperty("spring.data.redis.password", " ")
                .withProperty("etx.new-thing.client-secret", "dev-only-added-later")
                .withProperty("spring.datasource.url", "jdbc:postgresql://localhost/x").withProperty("etx.site.url", "http://site.tn")
                .withProperty("server.reactive.session.cookie.secure", "false").withProperty("etx.scanner.enabled", "false")
                .withProperty("spring.mail.password", "").withProperty("etx.site.contact-email", ""));
        assertThat(problems).hasSize(11);
        assertThat(problems.toString()).doesNotContain("dev-only", "booking_pw", "6465");
    }

    @Test
    void acceptsRealSettings() {
        assertThat(ProductionSettings.problems(new MockEnvironment()
                .withProperty("etx.storage.secret-key", "k3Jd93kfL2").withProperty("etx.images.key", "a8f1c2")
                .withProperty("spring.datasource.password", "Zk39dk3").withProperty("spring.datasource.url", "jdbc:postgresql://postgres/x")
                .withProperty("etx.site.url", "https://site.tn").withProperty("etx.site.contact-email", "contact@site.tn").withProperty("server.reactive.session.cookie.secure", "true")
                .withProperty("etx.scanner.enabled", "true").withProperty("etx.email.enabled", "false").withProperty("spring.mail.password", "")
                .withProperty("etx.payment.sandbox.secret", "").withProperty("some.other", "localhost"))).isEmpty();
    }

    @Test
    void stopsOnlyProduction() {
        var program = new ApplicationContextRunner().withConfiguration(AutoConfigurations.of(ProductionCheckAutoConfiguration.class))
                .withPropertyValues("etx.a.secret=dev-only-a");
        program.run(started -> assertThat(started).hasNotFailed());
        program.withSystemProperties("spring.profiles.active=prod").run(started -> assertThat(started).getFailure()
                .hasMessageContaining("etx.a.secret").hasMessageNotContaining("dev-only"));
    }
}
