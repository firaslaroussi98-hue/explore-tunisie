package tn.exploretunisia.identity.provider;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import tn.exploretunisia.testsupport.TestInfrastructure;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;

/** A provider suspended before anybody listened must still be known as suspended. */
@Tag("integration")
class ProviderAnnouncementMigrationIT {

    @Test
    void everyProviderIsAnnouncedOnceButNoApplicant() {
        Map<String, Supplier<Object>> settings = new HashMap<>();
        TestInfrastructure.postgres(settings::put);
        var database = new DriverManagerDataSource(settings.get("spring.datasource.url").get().toString(),
                settings.get("spring.datasource.username").get().toString(),
                settings.get("spring.datasource.password").get().toString());
        // Its own schema: the other tests use the same server.
        var flyway = Flyway.configure().dataSource(database).schemas("before_v6").locations("classpath:db/migration");
        flyway.target("5").load().migrate();
        JdbcClient jdbc = JdbcClient.create(database);
        UUID suspended = provider(jdbc, "SUSPENDED"), active = provider(jdbc, "ACTIVE");
        provider(jdbc, "APPLICANT");

        flyway.target("6").load().migrate();

        assertThat(jdbc.sql("""
                SELECT concat_ws(' ', aggregate_id, topic, payload::jsonb ->> 'aggregateVersion', payload::jsonb #>> '{payload,status}')
                  FROM before_v6.outbox_event""").query(String.class).list()).containsExactlyInAnyOrder(
                suspended + " identity.provider.v1 7 SUSPENDED", active + " identity.provider.v1 7 ACTIVE");
    }

    private static UUID provider(JdbcClient jdbc, String status) {
        UUID user = UUID.randomUUID(), id = UUID.randomUUID();
        jdbc.sql("INSERT INTO before_v6.user_profile (id, keycloak_user_id, email, created_at, updated_at, version) VALUES (?, ?, ?, now(), now(), 0)")
                .params(user, UUID.randomUUID(), id + "@example.test").update();
        jdbc.sql("""
                INSERT INTO before_v6.provider_profile (id, user_profile_id, business_name, contact_email, status, approved_at, created_at, updated_at, version)
                VALUES (?, ?, 'Kayak', 'a@example.test', ?, now(), now(), now(), 7)""").params(id, user, status).update();
        return id;
    }
}
