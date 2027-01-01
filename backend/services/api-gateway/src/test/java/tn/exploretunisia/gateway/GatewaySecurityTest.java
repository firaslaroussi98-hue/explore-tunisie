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
import org.springframework.http.HttpMethod;
import org.springframework.mock.web.server.MockWebSession;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.client.ClientAuthorizationException;
import org.springframework.security.oauth2.client.ReactiveOAuth2AuthorizedClientManager;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.web.reactive.function.client.WebClientRequestException;
import org.springframework.web.server.session.WebSessionManager;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.io.IOException;
import java.net.ConnectException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.locks.LockSupport;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.csrf;
import static org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.mockOidcLogin;
import static org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.springSecurity;

@SpringBootTest(properties = {"management.tracing.export.enabled=false",
        "SERVICE_RESPONSE_TIMEOUT=3s",
        "spring.autoconfigure.exclude=org.springframework.boot.session.data.redis.autoconfigure.SessionDataRedisAutoConfiguration"})
class GatewaySecurityTest {

    private static final List<HttpHeaders> RECEIVED = new CopyOnWriteArrayList<>();
    private static final HttpServer DOWNSTREAM = downstream();

    @DynamicPropertySource
    static void routes(DynamicPropertyRegistry registry) {
        String url = "http://localhost:" + DOWNSTREAM.getAddress().getPort();
        for (String name : List.of("catalog", "booking", "identity", "payment", "review", "notification", "assistant",
                "images", "web")) {
            registry.add("etx.routes." + name, () -> url);
        }
        registry.add("etx.routes.backoffice", () -> "http://localhost:1"); // nothing listens there
    }

    @Autowired
    private ApplicationContext context;

    @MockitoBean
    private RedisRateLimiter rateLimiter;

    @MockitoSpyBean
    private ReactiveOAuth2AuthorizedClientManager authorizedClients;

    @MockitoSpyBean
    private WebSessionManager sessions;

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
        client.get().uri("/api/v1/regions").exchange().expectStatus().isOk();
        client.get().uri("/api/v1/euro-rate").exchange().expectStatus().isOk();
        client.get().uri("/api/v1/partners/abcdefgh").exchange().expectStatus().isOk();
        client.get().uri("/api/v1/regions/cap-bon").exchange().expectStatus().isOk();
        client.get().uri("/api/v1/activities/positions").exchange().expectStatus().isOk();
    }

    @Test
    void reviewsAreReadableWithoutASessionButNotTheSpaceOfTheProvider() {
        client.get().uri("/api/v1/activities/x/reviews").exchange().expectStatus().isOk();
        client.get().uri("/api/v1/cancellation-policies").exchange().expectStatus().isOk();
        client.get().uri("/api/v1/providers/x/reviews").exchange().expectStatus().isOk();
        client.get().uri("/api/v1/providers/x/reviews/summary").exchange().expectStatus().isOk();
        client.get().uri("/api/v1/provider/reviews").exchange().expectStatus().isUnauthorized();
        client.mutateWith(mockOidcLogin()).get().uri("/api/v1/provider/reviews").exchange().expectStatus().isOk();
    }

    @Test
    void theAssistantNeedsNoSessionButAPageOfThisSite() {
        client.mutateWith(csrf()).post().uri("/api/v1/assistant/messages").exchange().expectStatus().isOk();
        client.post().uri("/api/v1/assistant/messages").exchange().expectStatus().isForbidden();
        client.get().uri("/api/v1/assistant/messages").exchange().expectStatus().isUnauthorized();
        verify(rateLimiter).isAllowed(eq("ASSISTANT"), any());
    }

    @Test
    void aPhotoCanBeCachedForEverybody() {
        client.get().uri("/images/signature/photo.webp").header("Cookie", "SESSION=secret").exchange()
                .expectStatus().isOk().expectHeader().doesNotExist("Set-Cookie");
        assertThat(RECEIVED).singleElement().satisfies(headers -> assertThat(headers.headerNames()).doesNotContain("Cookie"));
        client.get().uri("/fr").exchange().expectHeader().exists("Set-Cookie");
    }

    @Test
    void anUnreachableServiceIsA503ProblemWithoutInternalDetails() {
        client.get().uri("/backoffice/").exchange()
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
    void everyServiceAnswersForItsOwnAuditLogHistoryAndFailedEvents() {
        for (String service : List.of("catalog", "booking", "identity", "payment", "review", "notification")) {
            for (String path : List.of("audit-log/", "history/", "failed-events/")) {
                String uri = "/api/v1/admin/" + path + service + "-service";
                client.get().uri(uri).exchange().expectStatus().isUnauthorized();
                client.mutateWith(mockOidcLogin()).get().uri(uri).exchange().expectStatus().isOk();
            }
        }
        client.mutateWith(mockOidcLogin()).get().uri("/api/v1/admin/audit-log/other-service").exchange().expectStatus().isNotFound();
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
                .cookie("__Host-ETX_SESSION", "secret").header("Authorization", "Bearer forged")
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
    void theLoginPageOpensForAKnownPurposeAndNothingElseIsPassedOn() {
        for (var known : Map.of("login", "prompt=login", "password", "kc_action=UPDATE_PASSWORD", "email", "kc_action=UPDATE_EMAIL").entrySet()) {
            client.get().uri("/login?returnTo=/fr/profile&action=" + known.getKey()).exchange().expectStatus().isFound()
                    .expectHeader().location("/oauth2/authorization/keycloak?action=" + known.getKey());
            client.get().uri("/oauth2/authorization/keycloak?action=" + known.getKey()).exchange()
                    .expectHeader().value("Location", location -> assertThat(location).contains(known.getValue(), "code_challenge="));
        }
        client.get().uri("/login?action=delete_account").exchange().expectHeader().location("/oauth2/authorization/keycloak");
        for (String other : List.of("action=delete_account", "kc_action=delete_account", "prompt=none", "action=")) {
            client.get().uri("/oauth2/authorization/keycloak?" + other).exchange().expectHeader().value("Location",
                    location -> assertThat(location).doesNotContain("kc_action", "prompt", "delete_account"));
        }
    }

    @Test
    void theArchiveAndTheClosingNeedASession() {
        for (String path : List.of("/api/v1/me/closure", "/api/v1/admin/archive/accounts", "/api/v1/admin/archive/reviews/x/restore",
                "/api/v1/admin/archive/categories", "/api/v1/admin/regions", "/api/v1/admin/regions/x", "/api/v1/admin/archive/regions/x/restore", "/api/v1/admin/archive/destinations/x/restore", "/api/v1/provider/earnings/months",
                "/api/v1/provider/reviews/months", "/api/v1/provider/bookings/overview", "/api/v1/admin/schedules/suspended", "/api/v1/provider/stays-application",
                "/api/v1/provider/stays-application/submit", "/api/v1/admin/providers/x/stays/withdraw", "/api/v1/admin/euro-rates",
                "/api/v1/partner/earnings", "/api/v1/partner/earnings/entries", "/api/v1/partner/earnings/months", "/api/v1/partner/payout-account",
                "/api/v1/admin/partner-earnings", "/api/v1/admin/partner-earnings/x/payouts",
                "/api/v1/me/partner-application", "/api/v1/partner/profile", "/api/v1/admin/partners", "/api/v1/admin/partners/x", "/api/v1/admin/partners/x/accept")) {
            client.get().uri(path).exchange().expectStatus().isUnauthorized();
            client.mutateWith(mockOidcLogin()).get().uri(path).exchange().expectStatus().isOk();
        }
    }

    @Test
    void everyAnswerTellsTheBrowserWhatItMayDo() {
        for (String path : List.of("/fr", "/api/v1/activities", "/images/x.webp", "/api/v1/me")) {
            client.get().uri(path).exchange().expectHeader().valueMatches("Content-Security-Policy", ".*frame-ancestors 'none'.*")
                    .expectHeader().valueEquals("X-Content-Type-Options", "nosniff")
                    .expectHeader().valueEquals("X-Frame-Options", "DENY")
                    .expectHeader().valueEquals("Referrer-Policy", "same-origin")
                    .expectHeader().valueEquals("Cross-Origin-Opener-Policy", "same-origin")
                    .expectHeader().valueEquals("Cross-Origin-Resource-Policy", "same-origin")
                    .expectHeader().exists("Permissions-Policy");
        }
    }

    @Test
    void theTokenAgainstForgedWritesIsLockedToThisSite() {
        client.get().uri("/fr").exchange().expectHeader().value("Set-Cookie",
                cookie -> assertThat(cookie).startsWith("__Host-XSRF-TOKEN=").contains("Path=/", "Secure", "SameSite=Lax").doesNotContain("Domain"));
    }

    @Test
    void aBodyThatIsTooLargeStopsHere() {
        var person = client.mutateWith(mockOidcLogin()).mutateWith(csrf());
        String large = "x".repeat((int) BodyLimitFilter.MAX_BYTES + 1);
        person.post().uri("/api/v1/bookings").bodyValue(large).exchange().expectStatus().isEqualTo(413);
        // Without a length, the bytes are counted.
        person.post().uri("/api/v1/bookings").body(Flux.just(large.substring(9), "0123456789"), String.class).exchange()
                .expectStatus().isEqualTo(413);
        person.post().uri("/api/v1/bookings").bodyValue(large.substring(1)).exchange().expectStatus().isOk();
    }

    @Test
    void whoAsksTooMuchIsToldToWait() {
        when(rateLimiter.isAllowed(any(), any())).thenReturn(Mono.just(new RateLimiter.Response(false, Map.of())));
        client.get().uri("/api/v1/activities").exchange().expectStatus().isEqualTo(429).expectHeader().exists("Retry-After")
                .expectBody().jsonPath("$.code").isEqualTo("TOO_MANY_REQUESTS");
        for (String page : List.of("/fr", "/login", "/oauth2/authorization/keycloak", "/images/x.webp")) {
            client.get().uri(page).header("Accept", "text/html").exchange().expectStatus().isEqualTo(429)
                    .expectBody(String.class).value(body -> assertThat(body).contains("dir=\"rtl\""));
        }
        assertThat(RECEIVED).isEmpty();
    }

    @Test
    void onlyTheServerOfTheSiteLearnsWhoTheVisitorIsAndACallerCannotInventIt() {
        client.get().uri("/fr").header(VisitorKey.HEADER, "somebody.else").exchange().expectStatus().isOk();
        String given = RECEIVED.getFirst().getFirst(VisitorKey.HEADER);
        assertThat(given).matches("[A-Za-z0-9_-]{43}\\.[A-Za-z0-9_-]{43}");
        for (String path : List.of("/api/v1/activities", "/images/x.webp")) {
            RECEIVED.clear();
            client.get().uri(path).header(VisitorKey.HEADER, given).exchange().expectStatus().isOk();
            assertThat(RECEIVED.getFirst().containsHeader(VisitorKey.HEADER)).as(path).isFalse();
        }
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
            server.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
            server.createContext("/api/v1/categories", exchange -> LockSupport.parkNanos(Duration.ofSeconds(20).toNanos()));
            server.createContext("/", exchange -> {
                exchange.getRequestBody().readAllBytes();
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

    /** Keycloak ended the session: the token cannot be refreshed any more. */
    @Test
    void aLoginEndedByKeycloakIsA401AndEndsTheSession() {
        for (String path : List.of("/api/v1/activities", "/api/v1/me/bookings")) {
            MockWebSession session = currentSession();
            doReturn(Mono.error(new ClientAuthorizationException(new OAuth2Error("invalid_grant"), "keycloak")))
                    .when(authorizedClients).authorize(any());

            client.mutateWith(mockOidcLogin()).get().uri(path).exchange()
                    .expectStatus().isUnauthorized();

            assertThat(session.isExpired()).as(path).isTrue();
        }
        assertThat(RECEIVED).isEmpty();
    }

    /** Otherwise a restart of Keycloak would sign out everybody whose token is renewed in that minute. */
    @Test
    void aKeycloakThatFailsForAMomentKeepsTheSession() {
        for (Throwable failure : List.of(new ClientAuthorizationException(new OAuth2Error("invalid_token_response"), "keycloak"),
                new WebClientRequestException(new ConnectException("refused"), HttpMethod.POST, URI.create("http://keycloak/token"), HttpHeaders.EMPTY))) {
            MockWebSession session = currentSession();
            doReturn(Mono.error(failure)).when(authorizedClients).authorize(any());

            client.mutateWith(mockOidcLogin()).get().uri("/api/v1/me/bookings").exchange().expectStatus().isEqualTo(503);

            assertThat(session.isExpired()).isFalse();
        }
    }

    @Test
    void anEncodedAddressHasTheSameLimitAsThePlainOne() {
        for (String path : List.of("/login", "/%6Cogin", "/%6Fauth2/authorization/keycloak", "/logou%74")) {
            clearInvocations(rateLimiter);
            client.get().uri(URI.create(path)).exchange();
            verify(rateLimiter, atLeastOnce().description(path)).isAllowed(eq("LOGIN"), any());
        }
    }

    @Test
    void logoutRemovesTheWholeSessionWithItsTokens() {
        MockWebSession session = currentSession();

        client.mutateWith(mockOidcLogin()).mutateWith(csrf()).post().uri("/logout").exchange()
                .expectStatus().isSeeOther()
                .expectHeader().value("Location", location -> assertThat(location).contains("id_token_hint="));

        assertThat(session.isExpired()).isTrue();
    }

    @Test
    void aFailedLoginShowsAnErrorInsteadOfStartingAgain() {
        client.get().uri("/login/oauth2/code/keycloak?error=server_error&state=x").exchange()
                .expectStatus().isUnauthorized()
                .expectHeader().doesNotExist("Location")
                .expectBody(String.class).value(body -> assertThat(body).contains("href=\"/\""));
    }

    @Test
    void aServiceThatNeverAnswersIsGivenUp() {
        client.get().uri("/api/v1/categories").exchange().expectStatus().isEqualTo(504);
    }

    private MockWebSession currentSession() {
        MockWebSession session = new MockWebSession();
        session.start();
        doReturn(Mono.just(session)).when(sessions).getSession(any());
        return session;
    }
}
