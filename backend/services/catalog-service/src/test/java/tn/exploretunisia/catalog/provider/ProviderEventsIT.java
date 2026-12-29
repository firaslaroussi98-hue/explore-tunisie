package tn.exploretunisia.catalog.provider;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import tn.exploretunisia.catalog.activity.ActivitySamples;
import tn.exploretunisia.catalog.activity.adapter.in.web.dto.ActivitySummaryResponse;
import tn.exploretunisia.catalog.activity.application.ActivityEditor;
import tn.exploretunisia.catalog.activity.application.ActivityModeration;
import tn.exploretunisia.catalog.activity.application.ActivitySearchFilter;
import tn.exploretunisia.catalog.activity.application.ActivityService;
import tn.exploretunisia.catalog.provider.adapter.in.messaging.ProviderEventConsumer;
import tn.exploretunisia.commons.error.ResourceNotFoundException;
import tn.exploretunisia.testsupport.TestInfrastructure;

import java.time.Duration;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** A suspended provider disappears from the site, whatever the order or number of deliveries. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Tag("integration")
class ProviderEventsIT {

    @DynamicPropertySource
    static void infrastructure(DynamicPropertyRegistry registry) {
        TestInfrastructure.postgres(registry);
        TestInfrastructure.kafka(registry);
    }

    @Autowired
    private ProviderEventConsumer consumer;
    @Autowired
    private ActivityService activities;
    @Autowired
    private ActivityEditor editor;
    @Autowired
    private ActivityModeration moderation;
    @Autowired
    private KafkaTemplate<String, String> kafka;
    @Autowired
    private JdbcClient jdbc;
    @Autowired
    private MockMvc http;

    private final UUID provider = UUID.randomUUID();
    private UUID activity;

    @BeforeEach
    void aPublishedActivity() {
        ActivitySamples.signIn(UUID.randomUUID(), provider);
        var draft = editor.create(ActivitySamples.emptyDraft());
        activity = draft.id();
        var ready = editor.save(activity, draft.version(),
                ActivitySamples.content("Kayak", ActivitySamples.photo(jdbc, activity)));
        var sent = editor.submit(activity, ready.version());
        ActivitySamples.signIn(UUID.randomUUID(), null);
        moderation.approve(activity, sent.version());
        ActivitySamples.signIn(UUID.randomUUID(), provider);
    }

    @AfterEach
    void signOut() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void aSuspensionHidesTheActivitiesUntilItEnds() {
        assertThat(visible()).as("a provider we know nothing about yet").isTrue();
        consumer.onProviderChanged(event(UUID.randomUUID(), 1, "ACTIVE", "Djerba Kayak"));
        assertThat(visible()).isTrue();
        assertThat(activities.getPublic(activity).providerName()).isEqualTo("Djerba Kayak");

        consumer.onProviderChanged(event(UUID.randomUUID(), 2, "SUSPENDED", "Djerba Kayak"));
        assertThat(visible()).isFalse();
        assertThatThrownBy(() -> activities.getPublic(activity)).isInstanceOf(ResourceNotFoundException.class);
        assertThat(editor.get(activity).id()).isEqualTo(activity);

        consumer.onProviderChanged(event(UUID.randomUUID(), 3, "ACTIVE", "Djerba Kayak"));
        assertThat(visible()).isTrue();
        consumer.onProviderChanged(event(UUID.randomUUID(), 4, "CLOSED", "Djerba Kayak"));
        assertThat(visible()).isFalse();
        assertThatThrownBy(() -> activities.getPublic(activity)).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void aTripWithNightsNeedsACheckedLicenceAndDisappearsWithoutIt() throws Exception {
        consumer.onProviderChanged(event(UUID.randomUUID(), 1, "ACTIVE", "Douz Trips"));
        var draft = editor.create(ActivitySamples.emptyDraft());
        UUID trip = draft.id();
        var ready = editor.save(trip, draft.version(), ActivitySamples.trip("Trois jours au Sahara", ActivitySamples.photo(jdbc, trip)));
        assertThatThrownBy(() -> editor.submit(trip, ready.version())).hasMessageContaining("licence");

        consumer.onProviderChanged(licensed(2, true));
        var sent = editor.submit(trip, ready.version());
        consumer.onProviderChanged(licensed(3, false));
        ActivitySamples.signIn(UUID.randomUUID(), null);
        assertThatThrownBy(() -> moderation.approve(trip, sent.version())).as("withdrawn meanwhile").hasMessageContaining("licence");
        consumer.onProviderChanged(licensed(4, true));
        moderation.approve(trip, sent.version());

        assertThat(activities.getPublic(trip).trip().nights()).isEqualTo(2);
        assertThat(inSearch("true")).containsExactly(trip);
        assertThat(inSearch("false")).containsExactly(activity);
        assertThat(jdbc.sql("""
                SELECT (payload::json->'payload'->>'nights') || ' ' || (payload::json->'payload'->>'bookingNoticeHours') || ' '
                       || (payload::json->'payload'->'pickup'->0->>'place') || ' ' || (payload::json->'payload'->'pickup'->0->>'minutesBefore')
                  FROM outbox_event WHERE aggregate_id = ? AND event_type = 'activity.published.v1'""")
                .param(trip.toString()).query(String.class).single()).isEqualTo("2 240 Douz 30");

        consumer.onProviderChanged(licensed(5, false));
        assertThatThrownBy(() -> activities.getPublic(trip)).isInstanceOf(ResourceNotFoundException.class);
        assertThat(inSearch("true")).isEmpty();
        assertThat(visible()).as("the outings of one day stay").isTrue();
    }

    @Test
    void anActivityOfADayOrMoreFromBeforeTripsNeedsTheLicenceToo() throws Exception {
        consumer.onProviderChanged(licensed(1, false));
        assertThat(visible()).isTrue();
        jdbc.sql("UPDATE activity SET duration_minutes = 1440 WHERE id = ?").param(activity).update();
        assertThat(visible()).isFalse();
        assertThat(inSearch("false")).isEmpty();
        assertThatThrownBy(() -> activities.getPublic(activity)).isInstanceOf(ResourceNotFoundException.class);
        consumer.onProviderChanged(licensed(2, true));
        assertThat(visible()).isTrue();
    }

    private List<UUID> inSearch(String withNights) throws Exception {
        String body = http.perform(get("/api/v1/activities").param("providerId", provider.toString()).param("withNights", withNights))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        List<String> ids = com.jayway.jsonpath.JsonPath.read(body, "$.items[*].id");
        return ids.stream().map(UUID::fromString).toList();
    }

    private String licensed(long version, boolean allowed) {
        return event(UUID.randomUUID(), version, "ACTIVE", "Douz Trips").replace("\"status\":", "\"staysAllowed\":" + allowed + ",\"status\":");
    }

    @Test
    void anOlderEventDoesNotUndoANewerOne() {
        consumer.onProviderChanged(event(UUID.randomUUID(), 5, "SUSPENDED", "New name"));
        consumer.onProviderChanged(event(UUID.randomUUID(), 4, "ACTIVE", "Old name"));
        assertThat(visible()).isFalse();
    }

    @Test
    void aRepeatedEventIsRememberedOnce() {
        UUID id = UUID.randomUUID();
        consumer.onProviderChanged(event(id, 1, "ACTIVE", "First"));
        consumer.onProviderChanged(event(id, 1, "SUSPENDED", "The same ID is never applied again"));
        assertThat(visible()).isTrue();
        assertThat(jdbc.sql("SELECT count(*) FROM processed_event WHERE event_id = ?").param(id)
                .query(Long.class).single()).isOne();
    }

    @Test
    void anUnreadableEventFailsInsteadOfBeingLost() {
        assertThatThrownBy(() -> consumer.onProviderChanged("not json")).isInstanceOf(RuntimeException.class);
        assertThatThrownBy(() -> consumer.onProviderChanged("{\"eventId\":\"" + UUID.randomUUID() + "\"}"))
                .isInstanceOf(RuntimeException.class);
    }

    @Test
    void eventsArriveThroughKafka() {
        kafka.send("identity.provider.v1", provider.toString(),
                event(UUID.randomUUID(), 1, "SUSPENDED", "Djerba Kayak"));
        await().atMost(Duration.ofSeconds(30)).until(() -> !visible());
    }

    @Test
    void aBrokenEventIsStoredWithoutStoppingTheOthersAndAnAdministratorHandlesItLater() throws Exception {
        kafka.send("identity.provider.v1", provider.toString(), "broken \0 " + provider);
        kafka.send("identity.provider.v1", provider.toString(), event(UUID.randomUUID(), 1, "ACTIVE", "Djerba Kayak"));
        await().atMost(Duration.ofSeconds(60)).until(() -> "Djerba Kayak".equals(activities.getPublic(activity).providerName()));
        UUID id = jdbc.sql("SELECT id FROM failed_event WHERE payload = ? AND status = 'OPEN'").param("broken  " + provider)
                .query(UUID.class).single();

        String path = "/api/v1/admin/failed-events/catalog-service";
        RequestPostProcessor admin = jwt().jwt(token -> token.subject(UUID.randomUUID().toString()))
                .authorities(new SimpleGrantedAuthority("ROLE_ADMIN"));
        http.perform(get(path + "?size=100").with(admin)).andExpect(status().isOk())
                .andExpect(jsonPath("$.items[?(@.id == '" + id + "')].topic").value("identity.provider.v1"));
        http.perform(post(path + "/" + id + "/retry").with(admin)).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("EVENT_FAILED_AGAIN"));

        // The cause is repaired: here, the event itself.
        jdbc.sql("UPDATE failed_event SET payload = ? WHERE id = ?")
                .params(event(UUID.randomUUID(), 2, "SUSPENDED", "Djerba Kayak"), id).update();
        assertThat(visible()).isTrue();
        http.perform(post(path + "/" + id + "/retry").with(admin)).andExpect(status().isNoContent());
        assertThat(visible()).isFalse();
        http.perform(post(path + "/" + id + "/retry").with(admin)).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("EVENT_ALREADY_CLOSED"));
        http.perform(post(path + "/" + id + "/give-up").with(admin).contentType(MediaType.APPLICATION_JSON)
                .content("{\"reason\": \" \"}")).andExpect(status().isBadRequest());
        http.perform(get("/api/v1/admin/audit-log/catalog-service?target=" + id + "&action=FAILED_EVENT_HANDLED").with(admin))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1));
        http.perform(get("/api/v1/admin/audit-log/catalog-service?size=1000").with(admin)).andExpect(status().isBadRequest());
    }

    /** Some rules of the database only speak at the end of the transaction. */
    @Test
    void aRetryThatFailsAtTheEndOfItsTransactionIsCounted() throws Exception {
        UUID id = UUID.randomUUID();
        jdbc.sql("INSERT INTO failed_event (id, topic, payload, error) VALUES (?, 'identity.provider.v1', ?, 'x')")
                .params(id, event(UUID.randomUUID(), 1, "SUSPENDED", "Djerba Kayak")).update();
        jdbc.sql("CREATE FUNCTION refuse_%1$s() RETURNS trigger LANGUAGE plpgsql AS $$ BEGIN RAISE EXCEPTION 'too late'; END $$"
                .formatted(id.toString().replace("-", ""))).update();
        jdbc.sql(("CREATE CONSTRAINT TRIGGER refuse_%1$s AFTER UPDATE ON failed_event DEFERRABLE INITIALLY DEFERRED FOR EACH ROW "
                + "WHEN (NEW.id = '%2$s' AND NEW.status = 'HANDLED') EXECUTE FUNCTION refuse_%1$s()")
                .formatted(id.toString().replace("-", ""), id)).update();
        http.perform(post("/api/v1/admin/failed-events/catalog-service/" + id + "/retry")
                        .with(jwt().jwt(token -> token.subject(UUID.randomUUID().toString())).authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("EVENT_FAILED_AGAIN"));
        assertThat(visible()).isTrue();
        assertThat(jdbc.sql("SELECT attempts || ' ' || status || ' ' || error FROM failed_event WHERE id = ?").param(id)
                .query(String.class).single()).startsWith("2 OPEN ").contains("too late");
    }

    private boolean visible() {
        return activities.searchPublic(ActivitySearchFilter.ALL, 0, 100).items().stream().map(ActivitySummaryResponse::id).anyMatch(activity::equals);
    }

    private String event(UUID id, long version, String status, String name) {
        return """
                {"eventId":"%s","eventType":"provider.changed","schemaVersion":1,"occurredAt":"2026-12-25T10:00:00Z",
                 "aggregateId":"%s","aggregateVersion":%d,
                 "payload":{"providerId":"%s","userId":"%s","businessName":"%s","status":"%s"}}
                """.formatted(id, provider, version, provider, UUID.randomUUID(), name, status);
    }
}
