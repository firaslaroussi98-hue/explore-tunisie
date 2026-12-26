package tn.exploretunisia.commons.event;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * Remembers handled events in the caller's transaction, so an event has its effect exactly once.
 * The service needs a {@code processed_event} table.
 */
public class ProcessedEvents {

    private final JdbcClient jdbc;

    public ProcessedEvents(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** @return false when this event was already handled */
    @Transactional(propagation = Propagation.MANDATORY)
    public boolean isNew(UUID eventId) {
        return jdbc.sql("INSERT INTO processed_event (event_id) VALUES (?) ON CONFLICT DO NOTHING")
                .param(eventId).update() == 1;
    }
}
