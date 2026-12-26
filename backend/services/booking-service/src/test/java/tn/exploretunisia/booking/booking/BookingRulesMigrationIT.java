package tn.exploretunisia.booking.booking;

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

/** Bookings made before version 4 keep their people, their name and a state that still exists. */
@Tag("integration")
class BookingRulesMigrationIT {

    @Test
    void olderBookingsFollowTheNewRules() {
        Map<String, Supplier<Object>> settings = new HashMap<>();
        TestInfrastructure.postgres(settings::put);
        var database = new DriverManagerDataSource(settings.get("spring.datasource.url").get().toString(),
                settings.get("spring.datasource.username").get().toString(),
                settings.get("spring.datasource.password").get().toString());
        // Its own schema: the other tests use the same server.
        var flyway = Flyway.configure().dataSource(database).schemas("before_v4").locations("classpath:db/migration");
        flyway.target("3").load().migrate();
        JdbcClient jdbc = JdbcClient.create(database);
        UUID session = UUID.randomUUID();
        jdbc.sql("""
                INSERT INTO before_v4.activity_schedule (id, activity_id, provider_id, activity_title, start_at, end_at, capacity,
                    price_amount, price_currency, status, created_at, updated_at)
                VALUES (?, gen_random_uuid(), gen_random_uuid(), 'Kayak', '2027-05-01T08:00Z', '2027-05-01T10:00Z', 9, 50000, 'TND',
                    'OPEN', now(), now())""").param(session).update();
        UUID family = booking(jdbc, session, "CONFIRMED", 7);
        for (int i = 0; i < 6; i++) {
            participant(jdbc, family, "Sami", "CHILD");
        }
        participant(jdbc, family, "Amel", "ADULT");
        UUID failed = booking(jdbc, session, "PAYMENT_FAILED", 1);

        flyway.target("4").load().migrate();

        assertThat(row(jdbc, family)).isEqualTo("CONFIRMED 1 6 Amel");
        assertThat(row(jdbc, failed)).isEqualTo("EXPIRED 1 0");
        assertThat(jdbc.sql("SELECT start_at - booking_closes_at = interval '12 hours' FROM before_v4.activity_schedule")
                .query(Boolean.class).single()).isTrue();
    }

    @Test
    void olderBookingsKeepTheRuleTheyWereMadeWith() {
        Map<String, Supplier<Object>> settings = new HashMap<>();
        TestInfrastructure.postgres(settings::put);
        var database = new DriverManagerDataSource(settings.get("spring.datasource.url").get().toString(),
                settings.get("spring.datasource.username").get().toString(),
                settings.get("spring.datasource.password").get().toString());
        var flyway = Flyway.configure().dataSource(database).schemas("before_v5").locations("classpath:db/migration");
        flyway.target("4").load().migrate();
        JdbcClient jdbc = JdbcClient.create(database);
        UUID session = UUID.randomUUID(), traveler = UUID.randomUUID();
        jdbc.sql("""
                INSERT INTO before_v5.activity_schedule (id, activity_id, provider_id, activity_title, start_at, end_at, booking_closes_at, capacity,
                    price_currency, status, created_at, updated_at)
                VALUES (?, gen_random_uuid(), gen_random_uuid(), 'Kayak', '2027-05-01T08:00Z', '2027-05-01T10:00Z', '2027-04-30T20:00Z', 9, 'TND',
                    'OPEN', now(), now())""").param(session).update();
        for (String policy : new String[]{"FLEXIBLE", "MODERATE", "STRICT", null}) {
            UUID booking = UUID.randomUUID();
            jdbc.sql("""
                    INSERT INTO before_v5.booking (id, schedule_id, activity_id, provider_id, customer_id, activity_title, unit_price_amount,
                        unit_price_currency, participants_count, total_amount, total_currency, status, created_at, updated_at,
                        session_start_at, session_end_at, adults, children, cancellation_policy)
                    VALUES (?, ?, gen_random_uuid(), gen_random_uuid(), ?, 'Kayak', 50000, 'TND', 1, 50000, 'TND', 'CANCELLED', now(), now(),
                        '2027-05-01T08:00Z', '2027-05-01T10:00Z', 1, 0, ?)""").params(booking, session, traveler, policy).update();
            jdbc.sql("INSERT INTO before_v5.booking_cancellation (id, booking_id, requested_by, cancelled_at) VALUES (gen_random_uuid(), ?, ?, now())")
                    .params(booking, "STRICT".equals(policy) ? UUID.randomUUID().toString() : traveler.toString()).update();
        }

        flyway.target("5").load().migrate();

        assertThat(jdbc.sql("""
                SELECT concat_ws(' ', cancellation_policy, cancellation_terms, cancelled_by)
                  FROM before_v5.booking b JOIN before_v5.booking_cancellation c ON c.booking_id = b.id""").query(String.class).list())
                .containsExactlyInAnyOrder("FLEXIBLE 24h:100 TRAVELER", "MODERATE 72h:100 24h:50 TRAVELER", "STRICT 168h:50 PROVIDER",
                        "0h:100 TRAVELER");
    }

    private static UUID booking(JdbcClient jdbc, UUID session, String status, int people) {
        UUID id = UUID.randomUUID();
        jdbc.sql("""
                INSERT INTO before_v4.booking (id, schedule_id, activity_id, provider_id, customer_id, activity_title,
                    unit_price_amount, unit_price_currency, participants_count, total_amount, total_currency, status, created_at, updated_at)
                VALUES (?, ?, gen_random_uuid(), gen_random_uuid(), gen_random_uuid(), 'Kayak', 50000, 'TND', ?, 50000, 'TND', ?, now(), now())""")
                .params(id, session, people, status).update();
        return id;
    }

    private static void participant(JdbcClient jdbc, UUID booking, String name, String age) {
        jdbc.sql("INSERT INTO before_v4.booking_participant VALUES (gen_random_uuid(), ?, ?, ?)").params(booking, name, age).update();
    }

    private static String row(JdbcClient jdbc, UUID booking) {
        return jdbc.sql("SELECT concat_ws(' ', status, adults, children, contact_name) FROM before_v4.booking WHERE id = ?")
                .param(booking).query(String.class).single();
    }
}
