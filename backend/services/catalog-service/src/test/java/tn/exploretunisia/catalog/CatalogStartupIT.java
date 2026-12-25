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
import tn.exploretunisia.catalog.activity.adapter.in.web.dto.CreateActivityRequest;
import tn.exploretunisia.catalog.activity.application.ActivityService;
import tn.exploretunisia.catalog.activity.domain.ActivityDomainException;
import tn.exploretunisia.catalog.activity.domain.ActivityStatus;
import tn.exploretunisia.catalog.destination.application.DestinationQueryService;
import tn.exploretunisia.testsupport.TestInfrastructure;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Starts the whole service on real PostgreSQL and Kafka: migrations run and match the entities. */
@SpringBootTest
@ActiveProfiles("test")
@Tag("integration")
class CatalogStartupIT {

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
}
