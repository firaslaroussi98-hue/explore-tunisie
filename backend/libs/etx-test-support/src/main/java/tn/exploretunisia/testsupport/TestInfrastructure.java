package tn.exploretunisia.testsupport;

import org.springframework.test.context.DynamicPropertyRegistry;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.UUID;

/**
 * Real PostgreSQL and Kafka for integration tests, from Testcontainers.
 *
 * <p>On a machine without Docker, point {@code ETX_TEST_PG} (for example
 * {@code localhost:5544}, user and password {@code postgres}) and {@code ETX_TEST_KAFKA} at
 * throwaway local servers instead. Every test JVM gets its own database.</p>
 */
public final class TestInfrastructure {

    private static final String EXTERNAL_PG = System.getenv("ETX_TEST_PG");
    private static final String EXTERNAL_KAFKA = System.getenv("ETX_TEST_KAFKA");

    private TestInfrastructure() {
    }

    public static void postgres(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> Postgres.URL);
        registry.add("spring.datasource.username", () -> Postgres.USER);
        registry.add("spring.datasource.password", () -> Postgres.PASSWORD);
    }

    public static void kafka(DynamicPropertyRegistry registry) {
        registry.add("KAFKA_BOOTSTRAP_SERVERS", () -> Kafka.SERVERS);
    }

    private static final class Postgres {
        static final String URL;
        static final String USER;
        static final String PASSWORD;

        static {
            if (EXTERNAL_PG != null) {
                USER = "postgres";
                PASSWORD = "postgres";
                String database = "test_" + UUID.randomUUID().toString().replace("-", "");
                String base = "jdbc:postgresql://" + EXTERNAL_PG + "/";
                try (Connection connection = DriverManager.getConnection(base + "postgres", USER, PASSWORD);
                     var statement = connection.createStatement()) {
                    statement.execute("CREATE DATABASE " + database);
                } catch (SQLException ex) {
                    throw new IllegalStateException("ETX_TEST_PG is set but unusable", ex);
                }
                URL = base + database;
            } else {
                PostgreSQLContainer container = new PostgreSQLContainer("postgres:18-alpine");
                container.start();
                URL = container.getJdbcUrl();
                USER = container.getUsername();
                PASSWORD = container.getPassword();
            }
        }
    }

    private static final class Kafka {
        static final String SERVERS;

        static {
            if (EXTERNAL_KAFKA != null) {
                SERVERS = EXTERNAL_KAFKA;
            } else {
                KafkaContainer container = new KafkaContainer("apache/kafka:4.4.0");
                container.start();
                SERVERS = container.getBootstrapServers();
            }
        }
    }
}
