package tn.exploretunisia.commons.metrics;

import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.binder.MeterBinder;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.jdbc.autoconfigure.JdbcClientAutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.util.Map;

/** What the dashboard and its alarms look at besides requests and memory. The numbers never name a person. */
@AutoConfiguration(after = JdbcClientAutoConfiguration.class)
@ConditionalOnBean(JdbcClient.class)
public class MetricsAutoConfiguration {

    private static final DatabaseGauge SIZE =
            new DatabaseGauge("etx.database.size", "Bytes of this database on the disk", "SELECT pg_database_size(current_database())");

    /** By the table that they need: not every service has all of them. */
    private static final Map<String, DatabaseGauge> OF_TABLES = Map.of(
            "failed_event", new DatabaseGauge("etx.failed.events", "Messages between services that wait for an administrator",
                    "SELECT count(*) FROM failed_event WHERE status = 'OPEN'"),
            "outbox_event", new DatabaseGauge("etx.outbox.delay", "Seconds that the oldest message has been waiting for Kafka",
                    "SELECT COALESCE(EXTRACT(EPOCH FROM now() - min(occurred_at)), 0) FROM outbox_event WHERE published_at IS NULL"),
            "record_history", new DatabaseGauge("etx.history.size", "Bytes of the history of all changes",
                    "SELECT pg_total_relation_size('record_history')"));

    @Bean
    MeterBinder databaseGauges(JdbcClient jdbc, ObjectProvider<DatabaseGauge> ofTheService) {
        return registry -> {
            register(registry, jdbc, SIZE);
            ofTheService.forEach(gauge -> register(registry, jdbc, gauge));
            OF_TABLES.forEach((table, gauge) -> {
                if (exists(jdbc, table)) {
                    register(registry, jdbc, gauge);
                }
            });
        };
    }

    private static void register(MeterRegistry registry, JdbcClient jdbc, DatabaseGauge gauge) {
        // When the database does not answer, Micrometer reports "not a number" and the alarm for missing numbers rings.
        Gauge.builder(gauge.name(), jdbc, client -> client.sql(gauge.sql()).query(Double.class).single())
                .description(gauge.description()).strongReference(true).register(registry);
    }

    private static boolean exists(JdbcClient jdbc, String table) {
        return jdbc.sql("SELECT to_regclass(?) IS NOT NULL").param(table).query(Boolean.class).single();
    }
}
