package tn.exploretunisia.catalog.provider;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import tn.exploretunisia.catalog.activity.adapter.in.web.dto.ActivitySummaryResponse;
import tn.exploretunisia.catalog.activity.adapter.in.web.dto.CreateActivityRequest;
import tn.exploretunisia.catalog.activity.application.ActivitySearchFilter;
import tn.exploretunisia.catalog.activity.application.ActivityService;
import tn.exploretunisia.catalog.provider.adapter.in.messaging.ProviderEventConsumer;
import tn.exploretunisia.commons.error.ResourceNotFoundException;
import tn.exploretunisia.testsupport.TestInfrastructure;

import java.time.Duration;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

/** A suspended provider disappears from the site, whatever the order or number of deliveries. */
@SpringBootTest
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
    private KafkaTemplate<String, String> kafka;
    @Autowired
    private JdbcClient jdbc;

    private final UUID provider = UUID.randomUUID();
    private UUID activity;

    @BeforeEach
    void aPublishedActivity() {
        activity = activities.createDraft(provider, new CreateActivityRequest("a-" + provider,
                jdbc.sql("SELECT id FROM category LIMIT 1").query(UUID.class).single(),
                jdbc.sql("SELECT id FROM destination LIMIT 1").query(UUID.class).single())).id();
        jdbc.sql("UPDATE activity SET status = 'PUBLISHED', title = 't', price_amount = 1000, "
                + "price_currency = 'TND', duration_minutes = 60, min_participants = 1, max_participants = 2, "
                + "published_at = now() WHERE id = ?").param(activity).update();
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
        assertThat(activities.getForProvider(activity, provider).id()).isEqualTo(activity);

        consumer.onProviderChanged(event(UUID.randomUUID(), 3, "ACTIVE", "Djerba Kayak"));
        assertThat(visible()).isTrue();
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
    void anUnreadableEventFailsSoItReachesTheDeadLetterTopic() {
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

    private boolean visible() {
        return activities.searchPublic(new ActivitySearchFilter(null, null, null, null, null, null, null),
                PageRequest.of(0, 100)).items().stream().map(ActivitySummaryResponse::id).anyMatch(activity::equals);
    }

    private String event(UUID id, long version, String status, String name) {
        return """
                {"eventId":"%s","eventType":"provider.changed","schemaVersion":1,"occurredAt":"2026-12-25T10:00:00Z",
                 "aggregateId":"%s","aggregateVersion":%d,
                 "payload":{"providerId":"%s","userId":"%s","businessName":"%s","status":"%s"}}
                """.formatted(id, provider, version, provider, UUID.randomUUID(), name, status);
    }
}
