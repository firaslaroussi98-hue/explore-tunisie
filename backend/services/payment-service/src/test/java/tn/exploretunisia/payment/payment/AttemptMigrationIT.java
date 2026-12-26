package tn.exploretunisia.payment.payment;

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

/** Payments from before version 4 keep what was paid, and nothing that is unclear is forgotten. */
@Tag("integration")
class AttemptMigrationIT {

    private JdbcClient jdbc;

    @Test
    void olderPaymentsKeepTheirAttempts() {
        Map<String, Supplier<Object>> settings = new HashMap<>();
        TestInfrastructure.postgres(settings::put);
        var database = new DriverManagerDataSource(settings.get("spring.datasource.url").get().toString(),
                settings.get("spring.datasource.username").get().toString(),
                settings.get("spring.datasource.password").get().toString());
        var flyway = Flyway.configure().dataSource(database).schemas("before_v4").locations("classpath:db/migration");
        flyway.target("3").load().migrate();
        jdbc = JdbcClient.create(database);
        UUID paid = payment("SUCCEEDED", "second"), waiting = payment("PENDING", null), failed = payment("FAILED", "only");
        attempt(paid, "first", "INITIATED");
        attempt(paid, "second", "INITIATED");
        attempt(failed, "only", "INITIATED");
        attempt(failed, null, "FAILED");
        jdbc.sql("""
                INSERT INTO before_v4.refund (id, payment_id, amount, currency, status, reason, requested_by, idempotency_key, requested_at, updated_at)
                VALUES (gen_random_uuid(), ?, 100000, 'TND', 'PROCESSING', 'too late', 'system:booking.refund-required', 'k', now(), now())""")
                .param(paid).update();

        flyway.target("4").load().migrate();

        assertThat(text("SELECT string_agg(coalesce(provider_reference, '-') || ' ' || status || ' ' || (next_check_at IS NOT NULL), ', ' ORDER BY provider_reference) "
                + "FROM before_v4.payment_attempt WHERE payment_id = ?", paid)).isEqualTo("first REDIRECTED true, second SUCCEEDED false");
        assertThat(text("SELECT p.status || ' ' || a.provider_reference FROM before_v4.payment p JOIN before_v4.payment_attempt a "
                + "ON a.id = p.succeeded_attempt_id WHERE p.id = ?", paid)).isEqualTo("SUCCEEDED second");
        assertThat(text("SELECT r.status || ' ' || r.reason || ' ' || a.provider_reference FROM before_v4.refund r JOIN before_v4.payment_attempt a "
                + "ON a.id = r.attempt_id WHERE r.payment_id = ?", paid)).isEqualTo("MANUAL_REQUIRED LATE_PAYMENT second");
        assertThat(text("SELECT status FROM before_v4.payment WHERE id = ?", waiting)).isEqualTo("PENDING");
        assertThat(text("SELECT status FROM before_v4.payment WHERE id = ?", failed)).isEqualTo("PENDING");
        assertThat(text("SELECT string_agg(DISTINCT status, ',') FROM before_v4.payment_attempt WHERE payment_id = ?", failed)).isEqualTo("FAILED");
    }

    private UUID payment(String status, String reference) {
        UUID id = UUID.randomUUID();
        jdbc.sql("""
                INSERT INTO before_v4.payment (id, booking_id, customer_id, amount, currency, status, provider, provider_reference, idempotency_key,
                    expires_at, created_at, updated_at)
                VALUES (?, gen_random_uuid(), gen_random_uuid(), 100000, 'TND', ?, 'sandbox', ?, ?, now(), now(), now())""")
                .params(id, status, reference, id.toString()).update();
        return id;
    }

    private void attempt(UUID payment, String reference, String status) {
        jdbc.sql("""
                INSERT INTO before_v4.payment_attempt (id, payment_id, provider, provider_reference, status, created_at)
                VALUES (gen_random_uuid(), ?, 'sandbox', ?, ?, now())""").params(payment, reference, status).update();
    }

    private String text(String sql, UUID id) {
        return jdbc.sql(sql).param(id).query(String.class).single();
    }
}
