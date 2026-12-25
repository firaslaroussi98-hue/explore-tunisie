package tn.exploretunisia.gateway;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cloud.gateway.filter.ratelimit.RateLimiter;
import org.springframework.cloud.gateway.filter.ratelimit.RedisRateLimiter;
import org.springframework.context.ApplicationContext;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Mono;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.csrf;
import static org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.mockOidcLogin;
import static org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.springSecurity;

@SpringBootTest(properties = {"management.tracing.export.enabled=false",
        "spring.autoconfigure.exclude=org.springframework.boot.session.data.redis.autoconfigure.SessionDataRedisAutoConfiguration"})
class GatewaySecurityTest {

    private static final List<HttpHeaders> RECEIVED = new CopyOnWriteArrayList<>();
    private static final HttpServer DOWNSTREAM = downstream();

    @DynamicPropertySource
    static void routes(DynamicPropertyRegistry registry) {
        String url = "http://localhost:" + DOWNSTREAM.getAddress().getPort();
        for (String name : List.of("catalog", "booking", "identity", "payment", "review", "notification",
                "provider-portal", "web")) {
            registry.add("etx.routes." + name, () -> url);
        }
        registry.add("etx.routes.admin-portal", () -> "http://localhost:1"); // nothing listens there
    }

    @Autowired
    private ApplicationContext context;

    @MockitoBean
    private RedisRateLimiter rateLimiter;

    private WebTestClient client;

    @BeforeEach
    void setUp() {
        RECEIVED.clear();
        when(rateLimiter.isAllowed(any(), any())).thenReturn(Mono.just(new RateLimiter.Response(true, Map.of())));
        // The first request also warms the gateway up, which is slow on a busy machine.
        client = WebTestClient.bindToApplicationContext(context).apply(springSecurity()).configureClient()
                .responseTimeout(Duration.ofSeconds(30)).build();
    }

    @AfterAll
    static void stop() {
        DOWNSTREAM.stop(0);
    }

    @Test
    void publicCatalogIsReadableWithoutASession() {
        client.get().uri("/api/v1/destinations/el-haouaria").exchange().expectStatus().isOk();
    }

    @Test
    void anUnreachableServiceIsA503ProblemWithoutInternalDetails() {
        client.get().uri("/admin/").exchange()
                .expectStatus().isEqualTo(503)
                .expectHeader().contentType("application/problem+json")
                .expectBody().json("{\"status\":503,\"code\":\"SERVICE_UNAVAILABLE\"}")
                .consumeWith(result -> assertThat(new String(result.getResponseBody())).doesNotContain("localhost"));
    }

    @Test
    void personalApiAnswers401InsteadOfRedirecting() {
        client.get().uri("/api/v1/me/bookings").exchange().expectStatus().isUnauthorized();
        assertThat(RECEIVED).isEmpty();
    }

    @Test
    void internalAndActuatorPathsAreNeverReachable() {
        var admin = client.mutateWith(mockOidcLogin().authorities(new SimpleGrantedAuthority("ROLE_ADMIN")));
        admin.get().uri("/internal/anything").exchange().expectStatus().isForbidden();
        admin.get().uri("/actuator/env").exchange().expectStatus().isForbidden();
        admin.get().uri("/api/v1/internal/bookings").exchange().expectStatus().isNotFound();
        assertThat(RECEIVED).isEmpty();
    }

    @Test
    void aWriteWithoutCsrfTokenIsRefused() {
        client.mutateWith(mockOidcLogin()).post().uri("/api/v1/bookings").exchange().expectStatus().isForbidden();
        assertThat(RECEIVED).isEmpty();
    }

    @Test
    void aWriteWithCsrfTokenReachesTheService() {
        client.mutateWith(mockOidcLogin()).mutateWith(csrf()).post().uri("/api/v1/bookings").exchange()
                .expectStatus().isOk();
    }

    @Test
    void aPaymentWebhookNeedsNoCsrfToken() {
        client.post().uri("/api/v1/webhooks/payments/sandbox").exchange().expectStatus().isOk();
    }

    @Test
    void theSessionTokenIsForwardedButNeverTheCookieOrACallerSuppliedToken() {
        client.mutateWith(mockOidcLogin()).get().uri("/api/v1/me/bookings")
                .cookie("ETX_SESSION", "secret").header("Authorization", "Bearer forged")
                .exchange().expectStatus().isOk();

        HttpHeaders headers = RECEIVED.getFirst();
        assertThat(headers.getFirst("Authorization")).isEqualTo("Bearer access-token");
        assertThat(headers.containsHeader("Cookie")).isFalse();
    }

    @Test
    void anAnonymousCallerCannotForwardItsOwnToken() {
        client.get().uri("/api/v1/activities").header("Authorization", "Bearer forged").exchange()
                .expectStatus().isOk();
        assertThat(RECEIVED.getFirst().containsHeader("Authorization")).isFalse();
    }

    @Test
    void theSessionEndpointNeverExposesATokenAndIsNotCached() {
        client.mutateWith(mockOidcLogin()).get().uri("/api/v1/session").exchange()
                .expectStatus().isOk()
                .expectHeader().valueEquals("Cache-Control", "no-store")
                .expectBody().jsonPath("$.authenticated").isEqualTo(true)
                .jsonPath("$.length()").isEqualTo(3);
        client.get().uri("/api/v1/session").exchange().expectBody().jsonPath("$.authenticated").isEqualTo(false);
    }

    @Test
    void loginUsesPkceAndStartsAtTheGateway() {
        client.get().uri("/oauth2/authorization/keycloak").exchange().expectStatus().isFound()
                .expectHeader().value("Location", location -> assertThat(location)
                        .contains("code_challenge_method=S256").contains("client_id=explore-tunisia-gateway"));
    }

    @Test
    void loginOnlyReturnsToPathsOfThisSite() {
        assertThat(LoginController.safePath("/ar/account?tab=a")).isEqualTo("/ar/account?tab=a");
        for (String hostile : List.of("//evil.test", "/\\evil.test", "https://evil.test", "javascript:alert(1)",
                "/ok\r\nLocation: x", "")) {
            assertThat(LoginController.safePath(hostile)).as(hostile).isEqualTo("/");
        }
    }

    private static HttpServer downstream() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
            server.createContext("/", exchange -> {
                HttpHeaders headers = new HttpHeaders();
                exchange.getRequestHeaders().forEach(headers::addAll);
                RECEIVED.add(headers);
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
