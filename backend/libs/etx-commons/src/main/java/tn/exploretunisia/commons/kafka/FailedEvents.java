package tn.exploretunisia.commons.kafka;

import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.support.TransactionOperations;
import tn.exploretunisia.commons.audit.AuditRecorder;
import tn.exploretunisia.commons.error.DomainException;
import tn.exploretunisia.commons.error.ResourceNotFoundException;
import tn.exploretunisia.commons.web.PageResponse;

import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * The events that this service could not handle, in its own {@code failed_event} table. An event that failed here may
 * have worked in the other services, so trying again concerns this service only.
 */
public class FailedEvents {

    private static final Logger log = LoggerFactory.getLogger(FailedEvents.class);
    private static final String TARGET = "FailedEvent";
    private static final int LONGEST_ERROR = 1000;
    private static final RowMapper<FailedEvent> ROW = (row, n) -> new FailedEvent(row.getObject("id", UUID.class),
            row.getString("topic"), row.getString("event_key"), row.getString("payload"), row.getString("error"),
            row.getInt("attempts"), row.getTimestamp("failed_at").toInstant());

    /** @param failedAt the first time */
    public record FailedEvent(UUID id, String topic, String key, String payload, String error, int attempts, Instant failedAt) {
    }

    /** Hands an event to the listeners of this service, in the thread and transaction of the caller. */
    @FunctionalInterface
    public interface Listeners {
        void handle(String topic, String key, String payload);
    }

    public static class RetryException extends DomainException {
        RetryException(String code, String message) {
            super(code, message);
        }
    }

    private final JdbcClient jdbc;
    private final TransactionOperations transaction;
    private final AuditRecorder audit;
    private final Listeners listeners;
    private final FailedEventAlert alert;

    public FailedEvents(JdbcClient jdbc, TransactionOperations transaction, AuditRecorder audit, Listeners listeners,
                        FailedEventAlert alert) {
        this.jdbc = jdbc;
        this.transaction = transaction;
        this.audit = audit;
        this.listeners = listeners;
        this.alert = alert;
    }

    /** When this fails, Kafka delivers the event again: it is either stored here or still there. */
    public void store(ConsumerRecord<?, ?> event, Exception failure) {
        UUID id = UUID.randomUUID();
        transaction.executeWithoutResult(status -> {
            jdbc.sql("INSERT INTO failed_event (id, topic, event_key, payload, error) VALUES (?, ?, ?, ?, ?)")
                    .params(id, event.topic(), text(event.key()), String.valueOf(text(event.value())), reason(failure)).update();
            alert.givenUp(id, event.topic());
        });
        log.error("Event {} of {} partition {} offset {} was given up", id, event.topic(), event.partition(), event.offset());
    }

    public PageResponse<FailedEvent> waiting(int page, int size) {
        long total = jdbc.sql("SELECT count(*) FROM failed_event WHERE status = 'OPEN'").query(Long.class).single();
        return PageResponse.of(jdbc.sql("SELECT * FROM failed_event WHERE status = 'OPEN' ORDER BY failed_at, id LIMIT ? OFFSET ?")
                .params(size, (long) page * size).query(ROW).list(), page, size, total);
    }

    /** The effect of the event, its new state and the trace of the retry exist together or not at all. */
    public void tryAgain(UUID id) {
        var waiting = new AtomicBoolean();
        try {
            transaction.executeWithoutResult(status -> {
                FailedEvent event = lock(id);
                waiting.set(true);
                audit.record("FAILED_EVENT_HANDLED", TARGET, id, event.topic());
                listeners.handle(event.topic(), event.key(), event.payload());
                close(id, "HANDLED");
            });
        } catch (RuntimeException failure) {
            if (!waiting.get()) {
                throw failure;
            }
            // From the listener, or from the database at the end of the transaction.
            transaction.executeWithoutResult(status -> {
                jdbc.sql("UPDATE failed_event SET attempts = attempts + 1, error = ? WHERE id = ? AND status = 'OPEN'")
                        .params(reason(failure), id).update();
                audit.record("FAILED_EVENT_FAILED_AGAIN", TARGET, id, null);
            });
            log.warn("Event {} failed again", id);
            throw new RetryException("EVENT_FAILED_AGAIN", "The event could not be handled this time either");
        }
    }

    /** For an event that can never work. It stays in the table. */
    public void giveUp(UUID id, String reason) {
        transaction.executeWithoutResult(status -> {
            lock(id);
            audit.record("FAILED_EVENT_GIVEN_UP", TARGET, id, reason);
            close(id, "GIVEN_UP");
        });
    }

    private FailedEvent lock(UUID id) {
        String status = jdbc.sql("SELECT status FROM failed_event WHERE id = ? FOR UPDATE").param(id).query(String.class)
                .optional().orElseThrow(() -> new ResourceNotFoundException("Failed event", id));
        if (!status.equals("OPEN")) {
            throw new RetryException("EVENT_ALREADY_CLOSED", "Somebody already decided about this event");
        }
        return jdbc.sql("SELECT * FROM failed_event WHERE id = ?").param(id).query(ROW).single();
    }

    private void close(UUID id, String status) {
        jdbc.sql("UPDATE failed_event SET status = ?, closed_at = now() WHERE id = ?").params(status, id).update();
    }

    /** PostgreSQL refuses the character 0, and a row that cannot be stored would stop the topic. */
    private static String text(Object value) {
        return value == null ? null : value.toString().replace("\0", "");
    }

    /** The innermost cause says what is wrong; the outer ones only say that a listener failed. */
    private static String reason(Throwable failure) {
        Throwable cause = failure;
        while (cause.getCause() != null && cause.getCause() != cause) {
            cause = cause.getCause();
        }
        String reason = text(cause.getClass().getSimpleName() + ": " + cause.getMessage());
        return reason.length() > LONGEST_ERROR ? reason.substring(0, LONGEST_ERROR) : reason;
    }
}
