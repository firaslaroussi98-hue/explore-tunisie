package tn.exploretunisia.catalog;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import tn.exploretunisia.commons.audit.AuditRecorder;
import tn.exploretunisia.catalog.activity.adapter.in.web.dto.CreateActivityRequest;
import tn.exploretunisia.catalog.activity.adapter.out.persistence.ActivityMediaRepository;
import tn.exploretunisia.catalog.activity.application.ActivityService;
import tn.exploretunisia.catalog.activity.domain.ActivityDomainException;
import tn.exploretunisia.catalog.activity.domain.ActivityMedia;
import tn.exploretunisia.catalog.activity.domain.ActivityStatus;
import tn.exploretunisia.catalog.activity.domain.MediaType;
import tn.exploretunisia.catalog.activity.domain.MediaVisibility;
import tn.exploretunisia.catalog.destination.application.DestinationQueryService;
import tn.exploretunisia.testsupport.AuditLogContract;
import tn.exploretunisia.testsupport.TestInfrastructure;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Starts the whole service on real PostgreSQL and Kafka: migrations run and match the entities. */
@SpringBootTest
@ActiveProfiles("test")
@Tag("integration")
class CatalogStartupIT implements AuditLogContract {

    @DynamicPropertySource
    static void infrastructure(DynamicPropertyRegistry registry) {
        TestInfrastructure.postgres(registry);
        TestInfrastructure.kafka(registry);
    }

    @Autowired
    private JdbcClient jdbc;

    @Autowired
    private DestinationQueryService destinations;

    @Test
    void theLaunchDestinationIsAvailableInThreeLanguages() {
        var destination = destinations.getBySlug("el-haouaria");

        assertThat(destination.nameAr()).isEqualTo("الهوارية");
        assertThat(List.of(destination.summaryEn(), destination.summaryFr(), destination.summaryAr()))
                .doesNotHaveDuplicates().noneMatch(String::isBlank);
    }

    @Autowired
    private ActivityService activities;

    @Autowired
    private ActivityMediaRepository mediaRepository;

    @Test
    void aProviderCanSaveAnIncompleteDraftButNotSubmitIt() {
        UUID provider = UUID.randomUUID();
        UUID category = jdbc.sql("SELECT id FROM category LIMIT 1").query(UUID.class).single();
        UUID destination = jdbc.sql("SELECT id FROM destination LIMIT 1").query(UUID.class).single();

        var draft = activities.createDraft(provider,
                new CreateActivityRequest("draft-" + provider, category, destination));

        assertThat(draft.status()).isEqualTo(ActivityStatus.DRAFT);
        // Read after the transaction, as the JSON writer does.
        assertThat(activities.listProviderActivities(provider, PageRequest.of(0, 20)).items())
                .singleElement().satisfies(row -> assertThat(row.languages()).isEmpty());
        assertThat(activities.getForProvider(draft.id(), provider).tags()).isEmpty();
        assertThatThrownBy(() -> activities.submitForReview(draft.id(), provider))
                .isInstanceOf(ActivityDomainException.class);
    }

    @Test
    void migrationsRunAndMatchTheEntities() {
        assertThat(jdbc.sql("SELECT count(*) FROM flyway_schema_history WHERE success").query(Long.class).single())
                .isPositive();
    }

    @Test
    void privateMediaAreOnlyShownToTheProvider() {
        UUID provider = UUID.randomUUID();
        UUID category = jdbc.sql("SELECT id FROM category LIMIT 1").query(UUID.class).single();
        UUID destination = jdbc.sql("SELECT id FROM destination LIMIT 1").query(UUID.class).single();
        UUID activity = activities.createDraft(provider,
                new CreateActivityRequest("media-" + provider, category, destination)).id();
        for (MediaVisibility visibility : MediaVisibility.values()) {
            mediaRepository.save(ActivityMedia.register(activity, visibility + "-" + activity, MediaType.IMAGE,
                    "image/webp", 1L, 0, visibility, Instant.now()));
        }
        jdbc.sql("UPDATE activity SET status = 'PUBLISHED', title = 't', price_amount = 1000, "
                + "price_currency = 'TND', duration_minutes = 60, min_participants = 1, max_participants = 2 "
                + "WHERE id = ?").param(activity).update();

        assertThat(activities.getForProvider(activity, provider).media()).hasSize(MediaVisibility.values().length);
        assertThat(activities.getPublic(activity).media()).singleElement()
                .satisfies(item -> assertThat(item.objectKey()).startsWith("PUBLIC"));
    }

    @Autowired
    private AuditRecorder audit;
    @Autowired
    private PlatformTransactionManager transactions;

    @Override
    public Tools auditTools() {
        return new Tools(audit, jdbc, transactions);
    }
}
