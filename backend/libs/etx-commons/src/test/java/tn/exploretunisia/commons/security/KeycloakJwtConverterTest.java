package tn.exploretunisia.commons.security;

import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class KeycloakJwtConverterTest {

    private final KeycloakJwtConverter converter = new KeycloakJwtConverter();

    @Test
    void mapsRealmRolesToRoleAuthorities() {
        Jwt jwt = token().claim("realm_access", Map.of("roles", List.of("PROVIDER", "TRAVELER"))).build();

        assertThat(converter.convert(jwt).getAuthorities()).extracting(GrantedAuthority::getAuthority)
                .containsExactlyInAnyOrder("ROLE_PROVIDER", "ROLE_TRAVELER");
    }

    @Test
    void grantsNothingWhenRolesAreMissingOrMalformed() {
        assertThat(converter.convert(token().build()).getAuthorities()).isEmpty();
        assertThat(converter.convert(token().claim("realm_access", "ADMIN").build()).getAuthorities()).isEmpty();
        assertThat(converter.convert(token().claim("scope", "ADMIN").build()).getAuthorities()).isEmpty();
    }

    private static Jwt.Builder token() {
        return Jwt.withTokenValue("t").header("alg", "none").subject("3f0c8a1e-0000-0000-0000-000000000001");
    }
}
