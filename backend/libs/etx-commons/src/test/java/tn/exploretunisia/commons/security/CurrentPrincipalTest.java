package tn.exploretunisia.commons.security;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CurrentPrincipalTest {

    private final CurrentPrincipal principal = new CurrentPrincipal();

    @AfterEach
    void signOut() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void theProviderComesFromTheToken() {
        UUID provider = UUID.randomUUID();
        signIn(Jwt.withTokenValue("t").header("alg", "none").subject(UUID.randomUUID().toString())
                .claim("provider_id", provider.toString()).build());
        assertThat(principal.providerId()).isEqualTo(provider);
    }

    @Test
    void aHotelIsNotAProviderAndNobodyDecidesAboutTheirOwn() {
        UUID hotel = UUID.randomUUID();
        signIn(Jwt.withTokenValue("t").header("alg", "none").subject(UUID.randomUUID().toString()).claim("partner_id", hotel.toString()).build());
        assertThat(principal.partnerId()).isEqualTo(hotel);
        assertThatThrownBy(principal::providerId).isInstanceOf(AccessDeniedException.class);
        assertThat(principal.actsFor(hotel)).isTrue();
        assertThat(principal.actsFor(UUID.randomUUID())).isFalse();
    }

    /** Guessing would create activities for a provider that does not exist. */
    @Test
    void withoutAProviderTheCallerIsRefused() {
        signIn(Jwt.withTokenValue("t").header("alg", "none").subject(UUID.randomUUID().toString()).build());
        assertThatThrownBy(principal::providerId).isInstanceOf(AccessDeniedException.class);
    }

    private static void signIn(Jwt jwt) {
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt));
    }
}
