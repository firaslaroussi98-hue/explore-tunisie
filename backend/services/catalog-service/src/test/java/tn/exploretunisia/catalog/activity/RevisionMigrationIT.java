package tn.exploretunisia.catalog.activity;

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

/** Activities written before version 5 keep their texts and their place on the site, and are found by the search. */
@Tag("integration")
class RevisionMigrationIT {

    @Test
    void existingActivitiesGetAVersion() {
        Map<String, Supplier<Object>> settings = new HashMap<>();
        TestInfrastructure.postgres(settings::put);
        var database = new DriverManagerDataSource(settings.get("spring.datasource.url").get().toString(),
                settings.get("spring.datasource.username").get().toString(),
                settings.get("spring.datasource.password").get().toString());
        // Its own schema: the other tests use the same server.
        var flyway = Flyway.configure().dataSource(database).schemas("before_v5").locations("classpath:db/migration");
        flyway.target("4").load().migrate();
        JdbcClient jdbc = JdbcClient.create(database);
        UUID live = insert(jdbc, "PUBLISHED", "Sortie en mer");
        UUID waiting = insert(jdbc, "PENDING_REVIEW", "رحلة بحرية");
        UUID draft = insert(jdbc, "DRAFT", null);
        UUID archived = insert(jdbc, "ARCHIVED", "Never public");

        UUID refused = insert(jdbc, "REJECTED", "Refusée");
        jdbc.sql("UPDATE before_v5.activity SET latitude = 37.05 WHERE id = ?").param(live).update();
        jdbc.sql("UPDATE before_v5.activity SET price_currency = 'EUR' WHERE id = ?").param(refused).update();
        jdbc.sql("""
                INSERT INTO before_v5.activity_status_history (id, activity_id, to_status, changed_by, reason, changed_at)
                VALUES (gen_random_uuid(), ?, 'REJECTED', 'staff', 'Trop court', now())""").param(refused).update();

        flyway.target("5").load().migrate();

        assertThat(version(jdbc, live)).isEqualTo("APPROVED FR Sortie en mer 45000 true");
        assertThat(version(jdbc, waiting)).as("it has no photo, so it cannot wait").isEqualTo("DRAFT AR رحلة بحرية 45000 false");
        assertThat(jdbc.sql("SELECT status FROM before_v5.activity WHERE id = ?").param(waiting)
                .query(String.class).single()).isEqualTo("DRAFT");
        assertThat(version(jdbc, draft)).isEqualTo("DRAFT FR - 45000 false");
        assertThat(version(jdbc, archived)).isEqualTo("DRAFT FR Never public 45000 false");
        assertThat(version(jdbc, refused)).as("euros do not become dinars").isEqualTo("REJECTED FR Refusée false");
        assertThat(jdbc.sql("SELECT decision_reason FROM before_v5.activity_revision WHERE activity_id = ?")
                .param(refused).query(String.class).single()).isEqualTo("Trop court");
        assertThat(jdbc.sql("SELECT content -> 'latitude' IS NULL FROM before_v5.activity_revision WHERE activity_id = ?")
                .param(live).query(Boolean.class).single()).as("half a position is no position").isTrue();

        flyway.target("6").load().migrate();
        assertThat(jdbc.sql("SELECT concat_ws(' | ', search_titles, search_words) FROM before_v5.activity WHERE id = ?")
                .param(live).query(String.class).single()).as("public before the search existed")
                .startsWith("Sortie en mer | sortie en mer").contains("sorties en bateau", "el haouaria");

        jdbc.sql("UPDATE before_v5.activity SET cancellation_policy_code = 'Free until the evening before' WHERE id = ?").param(live).update();
        flyway.target("7").load().migrate();
        assertThat(jdbc.sql("SELECT count(cancellation_policy_code) FROM before_v5.activity").query(Long.class).single()).isZero();
        assertThat(jdbc.sql("""
                SELECT concat_ws(' ', aggregate_id, topic, payload::jsonb #>> '{payload,status}', payload::jsonb #>> '{payload,priceAmount}')
                  FROM before_v5.outbox_event""").query(String.class).list())
                .as("booking-service learns only of the public one").containsExactly(live + " catalog.activity.v1 PUBLISHED 45000");
    }

    private static UUID insert(JdbcClient jdbc, String status, String title) {
        UUID id = UUID.randomUUID();
        jdbc.sql("""
                INSERT INTO before_v5.activity (id, provider_id, slug, title, category_id, destination_id, status,
                    duration_minutes, min_participants, max_participants, price_amount, price_currency, created_at, updated_at)
                VALUES (?, ?, ?, ?, '11111111-0000-0000-0000-000000000001', '22222222-0000-0000-0000-000000000001', ?,
                    60, 1, 5, 45000, 'TND', now(), now())""")
                .params(id, UUID.randomUUID(), "s-" + id, title, status).update();
        return id;
    }

    private static String version(JdbcClient jdbc, UUID activity) {
        return jdbc.sql("""
                SELECT concat_ws(' ', r.status, r.content ->> 'originalLanguage',
                    coalesce(r.content -> 'texts' -> (r.content ->> 'originalLanguage') ->> 'title', '-'),
                    r.content ->> 'priceAmount', coalesce(a.live_revision_id = r.id, false)::text)
                  FROM before_v5.activity a JOIN before_v5.activity_revision r ON r.activity_id = a.id WHERE a.id = ?""")
                .param(activity).query(String.class).single();
    }
}
