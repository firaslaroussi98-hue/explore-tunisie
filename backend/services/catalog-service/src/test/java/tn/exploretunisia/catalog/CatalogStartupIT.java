package tn.exploretunisia.catalog;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import tn.exploretunisia.commons.audit.AuditRecorder;
import tn.exploretunisia.commons.history.HistoryLog;
import tn.exploretunisia.catalog.activity.ActivitySamples;
import tn.exploretunisia.catalog.activity.application.ActivityEditor;
import tn.exploretunisia.catalog.activity.domain.ActivityDomainException;
import tn.exploretunisia.catalog.activity.domain.ActivityStatus;
import tn.exploretunisia.catalog.destination.application.DestinationQueryService;
import tn.exploretunisia.commons.kafka.FailedEvents;
import tn.exploretunisia.testsupport.AuditLogContract;
import tn.exploretunisia.testsupport.HistoryContract;
import tn.exploretunisia.testsupport.FailedEventsContract;
import tn.exploretunisia.testsupport.TestInfrastructure;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Starts the whole service on real PostgreSQL and Kafka: migrations run and match the entities. */
@SpringBootTest
@ActiveProfiles("test")
@Tag("integration")
class CatalogStartupIT implements AuditLogContract, FailedEventsContract, HistoryContract {

    @DynamicPropertySource
    static void infrastructure(DynamicPropertyRegistry registry) {
        TestInfrastructure.postgres(registry);
        TestInfrastructure.kafka(registry);
    }

    @Autowired
    private HistoryLog historyLog;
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
    private ActivityEditor editor;


    @Test
    void aProviderCanSaveAnIncompleteDraftButNotSubmitIt() {
        ActivitySamples.signIn(UUID.randomUUID(), UUID.randomUUID());
        try {
            var draft = editor.create(ActivitySamples.emptyDraft());
            assertThat(draft.status()).isEqualTo(ActivityStatus.DRAFT);
            assertThat(editor.list(PageRequest.of(0, 20)).items())
                    .singleElement().satisfies(row -> assertThat(row.title()).isNull());
            assertThatThrownBy(() -> editor.submit(draft.id(), draft.version()))
                    .isInstanceOf(ActivityDomainException.class);
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    @Test
    void migrationsRunAndMatchTheEntities() {
        assertThat(jdbc.sql("SELECT count(*) FROM flyway_schema_history WHERE success").query(Long.class).single())
                .isPositive();
    }

    @Autowired
    private AuditRecorder audit;
    @Autowired
    private PlatformTransactionManager transactions;

    @Autowired
    private FailedEvents failedEvents;

    @Override
    public FailedEventTools failedEventTools() {
        return new FailedEventTools(failedEvents, jdbc, "identity.provider.v1");
    }

    @Override
    public HistoryTools historyTools() {
        return new HistoryTools(historyLog, jdbc, transactions, Set.of("provider_copy", "session_copy", "review_copy", "activity_language", "activity_tag", "activity_status_history"));
    }

    @Override
    public Tools auditTools() {
        return new Tools(audit, jdbc, transactions);
    }
}
