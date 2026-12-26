package tn.exploretunisia.booking.schedule;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import tn.exploretunisia.booking.booking.adapter.in.web.dto.CreateBookingRequest;
import tn.exploretunisia.booking.booking.adapter.in.web.dto.ParticipantRequest;
import tn.exploretunisia.booking.booking.application.BookingService;
import tn.exploretunisia.booking.booking.domain.ParticipantAgeGroup;
import tn.exploretunisia.booking.booking.domain.SoldOutException;
import tn.exploretunisia.booking.integration.catalog.ActivitySnapshot;
import tn.exploretunisia.booking.integration.catalog.CatalogClient;
import tn.exploretunisia.booking.schedule.adapter.in.web.dto.CreateScheduleRequest;
import tn.exploretunisia.booking.schedule.application.ScheduleService;
import tn.exploretunisia.testsupport.TestInfrastructure;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** The search copies free places from these events, so none may be missing, out of order or personal. */
@SpringBootTest
@ActiveProfiles("test")
@Tag("integration")
class SessionAvailabilityIT {

    @DynamicPropertySource
    static void infrastructure(DynamicPropertyRegistry registry) {
        TestInfrastructure.postgres(registry);
        TestInfrastructure.kafka(registry);
    }

    @MockitoBean
    private CatalogClient catalog;
    @Autowired
    private ScheduleService sessions;
    @Autowired
    private BookingService bookings;
    @Autowired
    private JdbcClient jdbc;
    @Autowired
    private JsonMapper json;

    private final UUID provider = UUID.randomUUID();
    private final UUID activity = UUID.randomUUID();
    private final Instant start = Instant.now().plus(3, ChronoUnit.DAYS).truncatedTo(ChronoUnit.SECONDS);

    @BeforeEach
    void aPublishedActivity() {
        ActivitySnapshot snapshot = mock();
        when(snapshot.providerId()).thenReturn(provider);
        when(snapshot.title()).thenReturn("Kayak");
        when(catalog.fetchPublishedActivity(any())).thenReturn(snapshot);
    }

    @Test
    void aNewSessionIsAnnouncedWithItsWholeState() {
        UUID session = newSession(4);

        JsonNode event = events(session).getLast();
        assertThat(event.get("eventType").asString()).isEqualTo("availability.changed.v1");
        assertThat(event.get("aggregateId").asString()).isEqualTo(session.toString());
        JsonNode state = event.get("payload");
        assertThat(state.propertyNames()).as("nothing about people").containsExactlyInAnyOrder(
                "sessionId", "activityId", "providerId", "startAt", "endAt", "status", "capacity", "remaining");
        assertThat(state.get("activityId").asString()).isEqualTo(activity.toString());
        assertThat(Instant.parse(state.get("startAt").asString())).isEqualTo(start);
        assertThat(state.get("status").asString()).isEqualTo("OPEN");
        assertThat(state.get("remaining").asInt()).isEqualTo(4);
    }

    @Test
    void everyChangeOfTheFreePlacesIsAnnouncedInOrder() {
        UUID session = newSession(4);
        UUID customer = UUID.randomUUID();
        UUID cancelled = bookings.create(customer, request(session, 3), null).id();
        assertThatThrownBy(() -> bookings.create(customer, request(session, 2), null))
                .isInstanceOf(SoldOutException.class);
        bookings.requestCancellation(cancelled, customer, null);
        UUID unpaid = bookings.create(customer, request(session, 1), null).id();
        bookings.failPayment(unpaid, "refused");
        UUID forgotten = bookings.create(customer, request(session, 2), null).id();
        jdbc.sql("UPDATE booking SET hold_expires_at = now() - interval '1 minute' WHERE id = ?")
                .param(forgotten).update();
        bookings.expireDueHolds();

        assertThat(remaining(session)).containsExactly(4, 1, 4, 3, 4, 2, 4);
        assertThat(versions(session)).isSorted().doesNotHaveDuplicates();
    }

    @Test
    void bookingsAtTheSameTimeStayInOrder() throws Exception {
        UUID session = newSession(10);
        try (var pool = Executors.newFixedThreadPool(10)) {
            List<Callable<Object>> together = IntStream.range(0, 10).<Callable<Object>>mapToObj(
                    i -> () -> bookings.create(UUID.randomUUID(), request(session, 1), null)).toList();
            for (var result : pool.invokeAll(together)) {
                result.get();
            }
        }
        assertThat(remaining(session)).containsExactly(10, 9, 8, 7, 6, 5, 4, 3, 2, 1, 0);
        assertThat(versions(session)).isSorted().doesNotHaveDuplicates();
    }

    private UUID newSession(int capacity) {
        return sessions.createSchedule(provider, activity, new CreateScheduleRequest(start,
                start.plus(2, ChronoUnit.HOURS), capacity, 50_000L, "TND")).id();
    }

    private static CreateBookingRequest request(UUID session, int people) {
        return new CreateBookingRequest(session, IntStream.range(0, people)
                .mapToObj(i -> new ParticipantRequest("Traveler " + i, ParticipantAgeGroup.ADULT)).toList());
    }

    private List<JsonNode> events(UUID session) {
        return jdbc.sql("""
                        SELECT payload FROM outbox_event WHERE topic = 'booking.availability.v1' AND aggregate_id = ?
                         ORDER BY sequence""")
                .param(session.toString()).query(String.class).list().stream().map(json::readTree).toList();
    }

    private List<Integer> remaining(UUID session) {
        return events(session).stream().map(event -> event.get("payload").get("remaining").asInt()).toList();
    }

    private List<Long> versions(UUID session) {
        return events(session).stream().map(event -> event.get("aggregateVersion").asLong()).toList();
    }
}
