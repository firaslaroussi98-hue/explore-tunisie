package tn.exploretunisia.booking.schedule;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import tn.exploretunisia.booking.BookingIntegrationTest;
import tn.exploretunisia.booking.BookingSamples;
import tn.exploretunisia.booking.booking.application.BookingService;
import tn.exploretunisia.booking.booking.domain.BookingDomainException;
import tn.exploretunisia.booking.schedule.application.ScheduleService;
import tools.jackson.databind.JsonNode;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static tn.exploretunisia.booking.BookingSamples.key;
import static tn.exploretunisia.booking.BookingSamples.people;

/** The search copies free places from these events, so none may be missing, out of order or personal. */
class SessionAvailabilityIT extends BookingIntegrationTest {

    @Autowired
    private ScheduleService sessions;
    @Autowired
    private BookingService bookings;
    @Autowired
    private BookingSamples samples;

    @Test
    void aNewSessionIsAnnouncedWithItsWholeState() {
        UUID session = samples.session(4);

        JsonNode event = events(session).getLast();
        assertThat(event.get("eventType").asString()).isEqualTo("availability.changed.v1");
        assertThat(event.get("aggregateId").asString()).isEqualTo(session.toString());
        JsonNode state = event.get("payload");
        assertThat(state.propertyNames()).as("nothing about people").containsExactlyInAnyOrder("sessionId", "activityId",
                "providerId", "startAt", "endAt", "bookingClosesAt", "status", "capacity", "remaining");
        assertThat(state.get("activityId").asString()).isEqualTo(samples.activityOf(session).toString());
        assertThat(Duration.between(Instant.parse(state.get("bookingClosesAt").asString()),
                Instant.parse(state.get("startAt").asString()))).isEqualTo(Duration.ofHours(12));
        assertThat(state.get("status").asString()).isEqualTo("OPEN");
        assertThat(state.get("remaining").asInt()).isEqualTo(4);
    }

    @Test
    void everyChangeOfTheFreePlacesIsAnnouncedInOrder() {
        UUID session = samples.session(4), provider = samples.providerOf(session), customer = UUID.randomUUID();
        UUID cancelled = bookings.create(customer, people(session, 3), key()).id();
        assertThatThrownBy(() -> bookings.create(customer, people(session, 2), key()))
                .isInstanceOfSatisfying(BookingDomainException.class, ex -> {
                    assertThat(ex.errorCode()).isEqualTo("SCHEDULE_SOLD_OUT");
                    assertThat(ex.facts()).containsEntry("remainingCapacity", 1);
                });
        bookings.requestCancellation(cancelled, customer, null, null);
        UUID forgotten = bookings.create(customer, people(session, 2), key()).id();
        samples.holdEnded(forgotten);
        bookings.expireDueHolds();
        sessions.changeCapacity(provider, session, 6);
        sessions.close(provider, session);
        sessions.reopen(provider, session);
        bookings.create(customer, people(session, 1), key());
        bookings.cancelSession(session, provider, "storm");

        assertThat(remaining(session)).containsExactly(4, 1, 4, 2, 4, 6, 6, 6, 5, 5, 6);
        assertThat(events(session)).extracting(event -> event.get("payload").get("status").asString())
                .endsWith("OPEN", "CLOSED", "OPEN", "OPEN", "CANCELLED", "CANCELLED");
        assertThat(versions(session)).isSorted().doesNotHaveDuplicates();
    }

    @Test
    void bookingsAtTheSameTimeStayInOrder() throws Exception {
        UUID session = samples.session(10);
        try (var pool = Executors.newFixedThreadPool(10)) {
            List<Callable<Object>> together = IntStream.range(0, 10).<Callable<Object>>mapToObj(
                    i -> () -> bookings.create(UUID.randomUUID(), people(session, 1), key())).toList();
            for (var result : pool.invokeAll(together)) {
                result.get();
            }
        }
        assertThat(remaining(session)).containsExactly(10, 9, 8, 7, 6, 5, 4, 3, 2, 1, 0);
        assertThat(versions(session)).isSorted().doesNotHaveDuplicates();
    }

    private List<JsonNode> events(UUID session) {
        return samples.events("booking.availability.v1", session);
    }

    private List<Integer> remaining(UUID session) {
        return events(session).stream().map(event -> event.get("payload").get("remaining").asInt()).toList();
    }

    private List<Long> versions(UUID session) {
        return events(session).stream().map(event -> event.get("aggregateVersion").asLong()).toList();
    }
}
