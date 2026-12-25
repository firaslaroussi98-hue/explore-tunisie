package tn.exploretunisia.catalog;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import tn.exploretunisia.catalog.destination.application.DestinationQueryService;
import tn.exploretunisia.testsupport.TestInfrastructure;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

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

    @Test
    void migrationsRunAndMatchTheEntities() {
        assertThat(jdbc.sql("SELECT count(*) FROM flyway_schema_history WHERE success").query(Long.class).single())
                .isPositive();
    }
}
