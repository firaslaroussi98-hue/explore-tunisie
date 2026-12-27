package tn.exploretunisia.testsupport;

import org.springframework.test.context.DynamicPropertyRegistry;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.Network;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.images.builder.Transferable;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.MountableFile;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.Duration;
import java.util.UUID;

/**
 * Real PostgreSQL, Kafka, Keycloak and object storage for integration tests, from Testcontainers.
 *
 * <p>On a machine without Docker, point {@code ETX_TEST_PG} (for example
 * {@code localhost:5544}, user and password {@code postgres}), {@code ETX_TEST_KAFKA} and
 * {@code ETX_TEST_S3} (with the development keys and bucket)
 * and {@code ETX_TEST_IMAGES} (imgproxy, reading that storage)
 * and {@code ETX_TEST_CLAMAV} (ClamAV)
 * and {@code ETX_TEST_KEYCLOAK} (with our realm) at throwaway local servers instead. Every test JVM gets its own database.</p>
 */
public final class TestInfrastructure {

    private static final String EXTERNAL_PG = System.getenv("ETX_TEST_PG");
    private static final String EXTERNAL_KAFKA = System.getenv("ETX_TEST_KAFKA");

    private static final String EXTERNAL_S3 = System.getenv("ETX_TEST_S3");
    private static final String EXTERNAL_CLAMAV = System.getenv("ETX_TEST_CLAMAV");
    private static final String EXTERNAL_IMAGES = System.getenv("ETX_TEST_IMAGES");
    private static final String EXTERNAL_KEYCLOAK = System.getenv("ETX_TEST_KEYCLOAK");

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

    public static void storage(DynamicPropertyRegistry registry) {
        registry.add("etx.storage.endpoint", () -> Storage.URL);
        registry.add("etx.storage.public-endpoint", () -> Storage.URL);
    }

    /** ClamAV with its real signatures. */
    public static void scanner(DynamicPropertyRegistry registry) {
        registry.add("etx.scanner.host", () -> Scanner.ADDRESS.split(":")[0]);
        registry.add("etx.scanner.port", () -> Scanner.ADDRESS.split(":")[1]);
    }

    /** imgproxy, with the development key and salt. It reads the photos of {@link #storage}. */
    public static void images(DynamicPropertyRegistry registry) {
        registry.add("etx.images.internal-url", () -> Images.URL);
    }

    /** Our realm with its demo users. */
    public static String keycloakUrl() {
        return Keycloak.URL;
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

    private static final class Keycloak {
        static final String URL;

        static {
            if (EXTERNAL_KEYCLOAK != null) {
                URL = "http://" + EXTERNAL_KEYCLOAK;
            } else {
                // Tests run in backend/services/<service>.
                GenericContainer<?> container = new GenericContainer<>("quay.io/keycloak/keycloak:26.8.4")
                        .withCopyFileToContainer(
                                MountableFile.forHostPath("../../../infra/keycloak/realm-export.json"),
                                "/opt/keycloak/data/import/realm-export.json")
                        .withCommand("start-dev", "--import-realm")
                        .withExposedPorts(8080)
                        .waitingFor(Wait.forHttp("/realms/explore-tunisia").forStatusCode(200)
                                .withStartupTimeout(Duration.ofMinutes(5)));
                container.start();
                URL = "http://" + container.getHost() + ":" + container.getMappedPort(8080);
            }
        }
    }

    private static final class Storage {
        static final String URL;
        static final Network NETWORK = Network.newNetwork();

        static {
            if (EXTERNAL_S3 != null) {
                URL = "http://" + EXTERNAL_S3;
            } else {
                // The same keys and bucket as infra/docker-compose/init/storage/s3.json.
                String access = """
                        {"identities": [{"name": "identity-service",
                          "credentials": [{"accessKey": "etx-identity", "secretKey": "dev-only-storage-secret"}],
                          "actions": ["Read:provider-documents", "Write:provider-documents",
                                      "List:provider-documents"]},
                         {"name": "catalog-service",
                          "credentials": [{"accessKey": "etx-catalog", "secretKey": "dev-only-catalog-storage-secret"}],
                          "actions": ["Read:activity-photos", "Write:activity-photos", "List:activity-photos"]},
                         {"name": "imgproxy",
                          "credentials": [{"accessKey": "etx-imgproxy", "secretKey": "dev-only-imgproxy-storage-secret"}],
                          "actions": ["Read:activity-photos"]}]}
                        """;
                GenericContainer<?> container = new GenericContainer<>("chrislusf/seaweedfs:4.59")
                        .withCopyToContainer(Transferable.of(access), "/etc/seaweedfs/s3.json")
                        .withCommand("mini", "-dir=/data", "-s3.port=8333", "-s3.config=/etc/seaweedfs/s3.json",
                                "-bucket=provider-documents,activity-photos")
                        .withNetwork(NETWORK).withNetworkAliases("storage")
                        .withExposedPorts(8333)
                        // Without keys the storage refuses, which shows that it is ready and private.
                        .waitingFor(Wait.forHttp("/").forStatusCode(403));
                container.start();
                URL = "http://" + container.getHost() + ":" + container.getMappedPort(8333);
            }
        }
    }

    private static final class Scanner {
        static final String ADDRESS;

        static {
            if (EXTERNAL_CLAMAV != null) {
                ADDRESS = EXTERNAL_CLAMAV;
            } else {
                GenericContainer<?> container = new GenericContainer<>("clamav/clamav:1.5.5-debian13-slim")
                        .withEnv("CLAMAV_NO_FRESHCLAMD", "true").withExposedPorts(3310)
                        .waitingFor(Wait.forSuccessfulCommand("clamdcheck.sh").withStartupTimeout(Duration.ofMinutes(5)));
                container.start();
                ADDRESS = container.getHost() + ":" + container.getMappedPort(3310);
            }
        }
    }

    private static final class Images {
        static final String URL;

        static {
            if (EXTERNAL_IMAGES != null) {
                URL = "http://" + EXTERNAL_IMAGES;
            } else {
                // The same settings as in infra/docker-compose.
                GenericContainer<?> container = new GenericContainer<>("ghcr.io/imgproxy/imgproxy:v4.0.28")
                        .withNetwork(Storage.NETWORK)
                        .withEnv("IMGPROXY_KEY", "6465762d6f6e6c792d696d6167652d6b6579")
                        .withEnv("IMGPROXY_SALT", "6465762d6f6e6c792d696d6167652d73616c74")
                        .withEnv("IMGPROXY_ALLOWED_SOURCES", "s3://activity-photos/")
                        .withEnv("IMGPROXY_USE_S3", "true")
                        .withEnv("IMGPROXY_S3_ENDPOINT", "http://storage:8333")
                        .withEnv("AWS_REGION", "us-east-1")
                        .withEnv("AWS_ACCESS_KEY_ID", "etx-imgproxy")
                        .withEnv("AWS_SECRET_ACCESS_KEY", "dev-only-imgproxy-storage-secret")
                        .withExposedPorts(8080)
                        .waitingFor(Wait.forHttp("/health").forStatusCode(200));
                container.start();
                URL = "http://" + container.getHost() + ":" + container.getMappedPort(8080);
            }
        }
    }
}
