package tn.exploretunisia.commons.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.KeySourceException;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKMatcher;
import com.nimbusds.jose.jwk.JWKSelector;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jose.jwk.source.JWKSetBasedJWKSource;
import com.nimbusds.jose.jwk.source.JWKSetCacheRefreshEvaluator;
import com.nimbusds.jose.proc.SecurityContext;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.security.oauth2.server.resource.autoconfigure.OAuth2ResourceServerAutoConfiguration;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;

/** The public keys of Keycloak while it is reachable, restarts, or stays away. */
class LoginKeysTest {

    private static final String ISSUER = "http://localhost/realms/test";
    private static RSAKey first;
    private static RSAKey second;

    private final AtomicInteger fetches = new AtomicInteger();
    private volatile RSAKey published = first;
    private volatile int status = 200;
    private HttpServer keycloak;
    private String address;

    @BeforeAll
    static void keys() throws Exception {
        first = new RSAKeyGenerator(2048).keyID("first").generate();
        second = new RSAKeyGenerator(2048).keyID("second").generate();
    }

    @BeforeEach
    void start() throws Exception {
        keycloak = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        keycloak.createContext("/certs", exchange -> {
            fetches.incrementAndGet();
            byte[] body = new JWKSet(published.toPublicJWK()).toString().getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(status, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        keycloak.start();
        address = "http://localhost:" + keycloak.getAddress().getPort() + "/certs";
    }

    @AfterEach
    void stop() {
        keycloak.stop(0);
    }

    @Test
    void aSignedInUserIsStillKnownFiveMinutesAfterKeycloakWentAway() throws Exception {
        try (var keys = LoginKeys.from(address)) {
            long start = System.currentTimeMillis();
            // It goes away at the worst moment: just before the keys are fetched again.
            assertThat(at(keys, start)).containsExactly("first");
            keycloak.stop(0);

            for (int seconds = 5; seconds <= 360; seconds += 5) {
                assertThat(at(keys, start + seconds * 1000L)).as("after %s s", seconds).containsExactly("first");
            }
        }
    }

    @Test
    void aKeycloakThatIsStartingAndAnswersWithAnErrorIsTheSameAsOneThatIsAway() throws Exception {
        try (var keys = LoginKeys.from(address)) {
            long start = System.currentTimeMillis();
            at(keys, start);
            status = 503;
            assertThat(at(keys, start + Duration.ofMinutes(6).toMillis())).containsExactly("first");
        }
    }

    @Test
    void noKeyIsTrustedLongerThanTenMinutesWithoutKeycloak() throws Exception {
        // Whatever the rhythm of the requests, because each answer is kept again for a while.
        for (int rhythm : List.of(1, 7, 20, 59, 61, 179, 539)) {
            status = 200;
            try (var keys = LoginKeys.from(address)) {
                long start = System.currentTimeMillis();
                at(keys, start);
                status = 503;
                for (int seconds = rhythm; seconds < 600; seconds += rhythm) {
                    try {
                        at(keys, start + seconds * 1000L);
                    } catch (KeySourceException tooOld) {
                        break;
                    }
                }
                assertThatThrownBy(() -> at(keys, start + Duration.ofMinutes(10).toMillis() + 1))
                        .as("a request every %s s", rhythm).isInstanceOf(KeySourceException.class);
            }
        }
    }

    @Test
    void aWithdrawnKeyIsRefusedAfterAMinuteWhileKeycloakAnswers() throws Exception {
        try (var keys = LoginKeys.from(address)) {
            long start = System.currentTimeMillis();
            assertThat(at(keys, start)).containsExactly("first");
            published = second;
            assertThat(at(keys, start + Duration.ofMinutes(1).toMillis() + 1)).containsExactly("second");
        }
    }

    @Test
    void aNewKeyIsKnownAtOnce() throws Exception {
        try (var keys = LoginKeys.from(address)) {
            at(keys, System.currentTimeMillis());
            published = second;
            assertThat(keys.get(new JWKSelector(new JWKMatcher.Builder().keyID("second").build()), null)).hasSize(1);
        }
    }

    @Test
    void theServicesUseTheseKeysAndStillCheckEverythingElse() {
        new WebApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(ServiceSecurityAutoConfiguration.class,
                        OAuth2ResourceServerAutoConfiguration.class))
                .withBean(EndpointRules.class, () -> requests -> { })
                .withPropertyValues("spring.security.oauth2.resourceserver.jwt.issuer-uri=" + ISSUER,
                        "spring.security.oauth2.resourceserver.jwt.audiences=api",
                        "spring.security.oauth2.resourceserver.jwt.jwk-set-uri=" + address)
                .run(context -> {
                    @SuppressWarnings("unchecked")
                    JWKSetBasedJWKSource<SecurityContext> keys = context.getBean(JWKSetBasedJWKSource.class);
                    at(keys, System.currentTimeMillis());
                    JwtDecoder decoder = context.getBean(JwtDecoder.class);
                    Instant soon = Instant.now().plusSeconds(300);

                    assertThat(decoder.decode(token(first, ISSUER, "api", soon)).getSubject()).isEqualTo("someone");
                    assertThat(fetches).as("the decoder has no other copy of the keys").hasValue(1);

                    refused(decoder, token(first, "http://elsewhere", "api", soon));
                    refused(decoder, token(first, ISSUER, "another-application", soon));
                    refused(decoder, token(first, ISSUER, "api", Instant.now().minusSeconds(120)));
                    refused(decoder, token(second, ISSUER, "api", soon));
                    RSAKey forged = new RSAKeyGenerator(2048).keyID("first").generate();
                    refused(decoder, token(forged, ISSUER, "api", soon));

                    // The grace period keeps keys, never logins.
                    keycloak.stop(0);
                    refused(decoder, token(first, ISSUER, "api", Instant.now().minusSeconds(120)));
                    refused(decoder, token(forged, ISSUER, "api", soon));
                    assertThat(decoder.decode(token(first, ISSUER, "api", soon)).getSubject()).isEqualTo("someone");
                });
    }

    private static void refused(JwtDecoder decoder, String token) {
        assertThatThrownBy(() -> decoder.decode(token)).isInstanceOf(JwtException.class);
    }

    private static List<String> at(JWKSetBasedJWKSource<SecurityContext> keys, long time) throws KeySourceException {
        return keys.getJWKSetSource().getJWKSet(JWKSetCacheRefreshEvaluator.noRefresh(), time, null)
                .getKeys().stream().map(key -> key.getKeyID()).toList();
    }

    private static String token(RSAKey key, String issuer, String audience, Instant expires) throws Exception {
        SignedJWT token = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).keyID(key.getKeyID()).build(),
                new JWTClaimsSet.Builder().subject("someone").issuer(issuer).audience(audience)
                        .issueTime(Date.from(expires.minusSeconds(300))).expirationTime(Date.from(expires)).build());
        token.sign(new RSASSASigner(key));
        return token.serialize();
    }
}
