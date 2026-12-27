package tn.exploretunisia.testsupport;

import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.context.SecurityContextHolder;
import tn.exploretunisia.commons.error.DomainException;
import tn.exploretunisia.commons.kafka.FailedEvents;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** For the database test of every service that listens to events. */
public interface FailedEventsContract {

    /** @param topic one that the service listens to */
    record FailedEventTools(FailedEvents events, JdbcClient jdbc, String topic) {
    }

    FailedEventTools failedEventTools();

    @Test
    default void anEventThatFailsAgainWaitsUntilAnAdministratorGivesItUp() {
        FailedEventTools tools = failedEventTools();
        UUID id = UUID.randomUUID();
        tools.jdbc().sql("INSERT INTO failed_event (id, topic, payload, error) VALUES (?, ?, 'not json', 'first error')")
                .params(id, tools.topic()).update();
        AuditLogContract.signIn(UUID.randomUUID());
        try {
            assertThatThrownBy(() -> tools.events().tryAgain(id)).isInstanceOfSatisfying(DomainException.class,
                    failure -> assertThat(failure.errorCode()).isEqualTo("EVENT_FAILED_AGAIN"));
            assertThat(tools.events().waiting(0, 100).items()).filteredOn(event -> event.id().equals(id)).singleElement()
                    .satisfies(event -> {
                        assertThat(event.attempts()).isEqualTo(2);
                        assertThat(event.error()).as("the listener of this service read it").contains("Exception")
                                .doesNotContain("first error", "Nothing listens");
                    });

            tools.events().giveUp(id, "It was a test");
            assertThat(tools.events().waiting(0, 100).items()).noneMatch(event -> event.id().equals(id));
            assertThatThrownBy(() -> tools.events().tryAgain(id)).isInstanceOfSatisfying(DomainException.class,
                    failure -> assertThat(failure.errorCode()).isEqualTo("EVENT_ALREADY_CLOSED"));
        } finally {
            SecurityContextHolder.clearContext();
        }
        List<String> trace = tools.jdbc().sql("SELECT action FROM audit_log WHERE target_id = ? ORDER BY occurred_at")
                .param(id.toString()).query(String.class).list();
        assertThat(trace).containsExactly("FAILED_EVENT_FAILED_AGAIN", "FAILED_EVENT_GIVEN_UP");
    }

    /** The team hears of it: from notification-service, or by an event of the others. */
    @Test
    default void anEventThatIsGivenUpIsAnnounced() {
        FailedEventTools tools = failedEventTools();
        String before = announced(tools);
        tools.events().store(new ConsumerRecord<>(tools.topic(), 0, 7, "key", "broken"), new IllegalArgumentException("incomplete"));
        assertThat(announced(tools)).isNotEqualTo(before);
        if (publishes(tools)) {
            // notification-service refuses an event without one of these.
            assertThat(tools.jdbc().sql("SELECT payload FROM outbox_event WHERE topic = 'operations.failure.v1'").query(String.class).list())
                    .allSatisfy(event -> assertThat(event).contains("\"eventId\":\"", "\"eventType\":\"event.given-up.v1\"", "\"occurredAt\":\"",
                            "\"aggregateVersion\":1", "\"service\":\"", "\"topic\":\""))
                    .anySatisfy(event -> assertThat(event).contains("\"topic\":\"" + tools.topic() + "\""));
        }
        tools.jdbc().sql("UPDATE failed_event SET status = 'GIVEN_UP', closed_at = now() WHERE payload = 'broken'").update();
    }

    private static String announced(FailedEventTools tools) {
        return tools.jdbc().sql(publishes(tools) ? "SELECT count(*)::text FROM outbox_event WHERE topic = 'operations.failure.v1'"
                : "SELECT COALESCE(sum(waiting), 0)::text FROM staff_alert").query(String.class).single();
    }

    private static boolean publishes(FailedEventTools tools) {
        return tools.jdbc().sql("SELECT to_regclass('outbox_event') IS NOT NULL").query(Boolean.class).single();
    }
}
