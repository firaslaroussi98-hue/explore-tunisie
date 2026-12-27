package tn.exploretunisia.commons.security;

import java.net.MalformedURLException;
import java.net.URI;
import java.net.URL;
import java.time.Duration;

import com.nimbusds.jose.jwk.source.JWKSetBasedJWKSource;
import com.nimbusds.jose.jwk.source.JWKSourceBuilder;
import com.nimbusds.jose.jwk.source.OutageTolerantJWKSetSource;
import com.nimbusds.jose.proc.SecurityContext;
import com.nimbusds.jose.util.DefaultResourceRetriever;
import com.nimbusds.jose.util.events.Event;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The public keys of Keycloak, with which a service checks that a login is genuine. They are fetched again in
 * the background before they are too old. While Keycloak does not answer, the last known keys stay in use, so
 * that a restart signs nobody out, but never longer than ten minutes after Keycloak gave them. See ADR-0028.
 */
final class LoginKeys {

    /** Without Keycloak, no key is trusted longer than this. */
    static final Duration LONGEST_USE = Duration.ofMinutes(10);
    /** How long an answer is kept, also one that was given from the last known keys. */
    private static final Duration KEPT = Duration.ofMinutes(1);
    private static final Duration FETCHED_BEFORE_THE_END = Duration.ofSeconds(15);
    private static final Duration LONGEST_FETCH = Duration.ofSeconds(10);
    private static final Duration CONNECT = Duration.ofSeconds(2);
    private static final Duration READ = Duration.ofSeconds(3);

    private static final Logger log = LoggerFactory.getLogger(LoginKeys.class);

    private LoginKeys() {
    }

    static JWKSetBasedJWKSource<SecurityContext> from(String address) {
        var fetch = new DefaultResourceRetriever((int) CONNECT.toMillis(), (int) READ.toMillis(),
                JWKSourceBuilder.DEFAULT_HTTP_SIZE_LIMIT);
        return (JWKSetBasedJWKSource<SecurityContext>) JWKSourceBuilder.<SecurityContext>create(url(address), fetch)
                .cache(KEPT.toMillis(), LONGEST_FETCH.toMillis())
                .refreshAheadCache(FETCHED_BEFORE_THE_END.toMillis(), true)
                // The last answer from old keys is itself kept for a while, so that while is taken off here.
                .outageTolerant(LONGEST_USE.minus(KEPT).toMillis(), LoginKeys::tell)
                // A new key must be known at once. The gateway limits how often one visitor can ask.
                .rateLimited(false)
                .build();
    }

    private static void tell(Event<OutageTolerantJWKSetSource<SecurityContext>, SecurityContext> event) {
        if (event instanceof OutageTolerantJWKSetSource.OutageEvent<SecurityContext> outage) {
            log.warn("Keycloak does not give its public keys ({}). The last known ones are used for at most {} s more",
                    outage.getException().getMessage(), Duration.ofMillis(outage.getRemainingTime()).plus(KEPT).toSeconds());
        }
    }

    private static URL url(String address) {
        try {
            return URI.create(address).toURL();
        } catch (MalformedURLException e) {
            throw new IllegalArgumentException("Not an address for the public keys of Keycloak: " + address, e);
        }
    }
}
