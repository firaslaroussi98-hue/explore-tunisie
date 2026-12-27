package tn.exploretunisia.testsupport;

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
}
