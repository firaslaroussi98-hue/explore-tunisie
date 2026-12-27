package tn.exploretunisia.gateway;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.session.ReactiveSessionRepository;
import org.springframework.session.Session;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.GenericContainer;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

/** Counting and sessions in a real Valkey. {@code ETX_TEST_VALKEY=host:port} uses an existing one. */
@Tag("integration")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = "management.tracing.export.enabled=false")
class GatewayValkeyIT {

    private static final AtomicReference<String> VISITOR = new AtomicReference<>();
    private static final HttpServer DOWNSTREAM = downstream();

    @LocalServerPort
    private int port;
    @Autowired
    private ReactiveSessionRepository<? extends Session> sessions;

    private final HttpClient http = HttpClient.newHttpClient();

    @DynamicPropertySource
    static void servers(DynamicPropertyRegistry registry) {
        String external = System.getenv("ETX_TEST_VALKEY");
        if (external != null) {
            registry.add("spring.data.redis.host", () -> external.split(":")[0]);
            registry.add("spring.data.redis.port", () -> external.split(":")[1]);
        } else {
            GenericContainer<?> valkey = new GenericContainer<>("valkey/valkey:9.2.2-alpine").withExposedPorts(6379);
            valkey.start();
            registry.add("spring.data.redis.host", valkey::getHost);
            registry.add("spring.data.redis.port", valkey::getFirstMappedPort);
        }
        for (String name : List.of("catalog", "booking", "identity", "payment", "review", "notification", "images", "web", "backoffice")) {
            registry.add("etx.routes." + name, () -> "http://localhost:" + DOWNSTREAM.getAddress().getPort());
        }
    }

    @AfterAll
    static void stop() {
        DOWNSTREAM.stop(0);
    }

    @Test
    void oneVisitorCannotUseUpTheSiteForTheOthers() throws Exception {
        assertThat(get("/fr", null)).isEqualTo(200);
        String visitor = VISITOR.get();
        // The one above was the first of the 60: when all of these arrive within a second, 59 pass and 141 are refused.
        long refused = IntStream.range(0, 200).parallel().filter(n -> get("/fr", null) == 429).count();
        assertThat(refused).as("60 at once, then 10 a second").isBetween(50L, 141L);
        assertThat(get("/api/v1/activities", null)).as("another kind of request").isEqualTo(200);

        long busy = IntStream.range(0, 300).parallel().filter(n -> get("/api/v1/activities", visitor + "x") == 429).count();
        assertThat(busy).as("an invented visitor counts for the address").isPositive();
    }

    @Test
    void aSessionThatEndedMeanwhileIsNotAnError() {
        assertThatCode(() -> saveAfterTheEnd(sessions)).doesNotThrowAnyException();
    }

    private static <S extends Session> void saveAfterTheEnd(ReactiveSessionRepository<S> sessions) {
        S session = sessions.createSession().block();
        session.setAttribute("name", "value");
        sessions.save(session).block();
        S late = sessions.findById(session.getId()).block();
        sessions.deleteById(session.getId()).block();
        late.setAttribute("name", "other");
        sessions.save(late).block();
        assertThat(sessions.findById(session.getId()).block()).as("it stays ended").isNull();
    }

    private int get(String path, String visitor) {
        try {
            HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path));
            if (visitor != null) {
                request.header(VisitorKey.HEADER, visitor);
            }
            return http.send(request.build(), HttpResponse.BodyHandlers.discarding()).statusCode();
        } catch (IOException | InterruptedException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static HttpServer downstream() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
            server.setExecutor(java.util.concurrent.Executors.newVirtualThreadPerTaskExecutor());
            server.createContext("/", exchange -> {
                String visitor = exchange.getRequestHeaders().getFirst(VisitorKey.HEADER);
                if (visitor != null) {
                    VISITOR.set(visitor);
                }
                exchange.sendResponseHeaders(200, -1);
                exchange.close();
            });
            server.start();
            return server;
        } catch (IOException ex) {
            throw new IllegalStateException(ex);
        }
    }
}
