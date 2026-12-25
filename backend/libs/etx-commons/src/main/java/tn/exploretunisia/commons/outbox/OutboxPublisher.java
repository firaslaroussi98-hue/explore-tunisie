package tn.exploretunisia.commons.outbox;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;
import org.springframework.kafka.core.KafkaOperations;
import org.springframework.scheduling.annotation.Scheduled;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/**
 * Sends outbox rows to Kafka in insertion order.
 *
 * <p>A PostgreSQL session lock lets only one instance publish at a time; without it two
 * instances would send the same rows twice and out of order. The lock disappears with its
 * connection, so a crashed instance never blocks the others. No transaction is open while
 * Kafka is called. Publishing stops at the first failure to keep the order.</p>
 */
public class OutboxPublisher {

    private static final Logger log = LoggerFactory.getLogger(OutboxPublisher.class);
    private static final long LOCK_KEY = 0x4554584F5554L; // "ETXOUT"
    private static final int BATCH_SIZE = 100;
    private static final long SEND_TIMEOUT_SECONDS = 10;

    private final DataSource dataSource;
    private final KafkaOperations<String, String> kafka;

    public OutboxPublisher(DataSource dataSource, KafkaOperations<String, String> kafka) {
        this.dataSource = dataSource;
        this.kafka = kafka;
    }

    @Scheduled(fixedDelayString = "${etx.outbox.poll-interval-ms:1000}")
    public void publishPending() {
        try (Connection connection = dataSource.getConnection()) {
            JdbcTemplate jdbc = new JdbcTemplate(new SingleConnectionDataSource(connection, true));
            if (!Boolean.TRUE.equals(jdbc.queryForObject("SELECT pg_try_advisory_lock(?)", Boolean.class, LOCK_KEY))) {
                return;
            }
            try {
                publishBatch(jdbc);
            } finally {
                jdbc.queryForObject("SELECT pg_advisory_unlock(?)", Boolean.class, LOCK_KEY);
            }
        } catch (SQLException ex) {
            log.warn("Outbox could not reach the database; will retry", ex);
        }
    }

    private void publishBatch(JdbcTemplate jdbc) {
        List<PendingEvent> batch = jdbc.query("""
                SELECT id, event_type, COALESCE(topic, event_type) AS topic, aggregate_id, payload FROM outbox_event
                 WHERE published_at IS NULL ORDER BY sequence LIMIT ?
                """, (row, n) -> new PendingEvent(row.getObject("id", UUID.class), row.getString("event_type"),
                row.getString("topic"),
                row.getString("aggregate_id"), row.getString("payload")), BATCH_SIZE);
        for (PendingEvent event : batch) {
            try {
                kafka.send(event.topic(), event.aggregateId(), event.payload())
                        .get(SEND_TIMEOUT_SECONDS, TimeUnit.SECONDS);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                return;
            } catch (Exception ex) {
                jdbc.update("UPDATE outbox_event SET attempts = attempts + 1, last_error = ? WHERE id = ?",
                        String.valueOf(ex.getMessage()), event.id());
                log.warn("Outbox publish failed for event {} ({}); will retry", event.id(), event.type());
                return;
            }
            jdbc.update("UPDATE outbox_event SET published_at = now(), last_error = NULL WHERE id = ?", event.id());
        }
    }

    private record PendingEvent(UUID id, String type, String topic, String aggregateId, String payload) {
    }
}
