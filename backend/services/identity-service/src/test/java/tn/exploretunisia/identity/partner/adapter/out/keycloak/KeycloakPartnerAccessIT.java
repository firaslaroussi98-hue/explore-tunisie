package tn.exploretunisia.identity.partner.adapter.out.keycloak;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.RestClient;
import tn.exploretunisia.identity.provider.adapter.out.keycloak.KeycloakProperties;
import tn.exploretunisia.identity.shared.keycloak.KeycloakRole;
import tn.exploretunisia.testsupport.TestInfrastructure;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Against a real Keycloak with our realm: the restricted account can do its work, and not more. */
@Tag("integration")
class KeycloakPartnerAccessIT {

    private final KeycloakProperties properties = new KeycloakProperties(TestInfrastructure.keycloakUrl(),
            "explore-tunisia", "etx-identity", "dev-only-identity-secret");
    private final KeycloakPartnerAccess access = new KeycloakPartnerAccess(properties);
    private RestClient admin;
    private UUID user;

    @BeforeEach
    void aTraveler() {
        var form = new LinkedMultiValueMap<String, String>();
        form.add("grant_type", "client_credentials");
        form.add("client_id", properties.clientId());
        form.add("client_secret", properties.clientSecret());
        String token = (String) RestClient.create(properties.url()).post()
                .uri("/realms/explore-tunisia/protocol/openid-connect/token")
                .contentType(MediaType.APPLICATION_FORM_URLENCODED).body(form).retrieve().body(Map.class)
                .get("access_token");
        admin = RestClient.builder().baseUrl(properties.url() + "/admin/realms/explore-tunisia")
                .defaultHeaders(headers -> headers.setBearerAuth(token)).build();
        String email = UUID.randomUUID() + "@example.test";
        String location = admin.post().uri("/users").contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("username", email, "email", email, "emailVerified", true, "enabled", true,
                        "firstName", "Amel", "lastName", "Test"))
                .retrieve().toBodilessEntity().getHeaders().getLocation().getPath();
        user = UUID.fromString(location.substring(location.lastIndexOf('/') + 1));
    }

    @Test
    void theRoleAndThePartnerAreGivenAndTheRoleIsTakenAway() {
        UUID partner = UUID.randomUUID();
        access.grant(user, partner);
        access.grant(user, partner);
        assertThat(roles()).contains("PARTNER");
        Map<?, ?> found = admin.get().uri("/users/{id}", user).retrieve().body(Map.class);
        assertThat(((Map<?, ?>) found.get("attributes")).get("partner_id")).isEqualTo(List.of(partner.toString()));
        assertThat(found.get("firstName")).as("nothing else changes").isEqualTo("Amel");
        assertThat(found.get("emailVerified")).isEqualTo(true);

        access.revoke(user);
        access.revoke(user);
        assertThat(roles()).doesNotContain("PARTNER");
    }

    @Test
    void aBlockedAccountStaysBlocked() {
        admin.put().uri("/users/{id}", user).contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("enabled", false, "requiredActions", List.of("CONFIGURE_TOTP"))).retrieve().toBodilessEntity();
        access.grant(user, UUID.randomUUID());
        Map<?, ?> found = admin.get().uri("/users/{id}", user).retrieve().body(Map.class);
        assertThat(found.get("enabled")).isEqualTo(false);
        assertThat(found.get("requiredActions")).isEqualTo(List.of("CONFIGURE_TOTP"));
        assertThat(found.get("email")).isNotNull();
    }

    @Test
    void aRealmWithoutTheRoleOrTheAttributeIsAnError() {
        assertThatThrownBy(() -> new KeycloakRole(properties, "NOT_THERE", "partner_id").grant(user, UUID.randomUUID()))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("NOT_THERE");
        assertThatThrownBy(() -> new KeycloakRole(properties, "PARTNER", "not_there").grant(user, UUID.randomUUID()))
                .isInstanceOf(RuntimeException.class);
    }

    @Test
    void aDeletedAccountIsNotAnError() {
        access.grant(UUID.randomUUID(), UUID.randomUUID());
        access.revoke(UUID.randomUUID());
    }

    private List<String> roles() {
        List<?> roles = admin.get().uri("/users/{id}/role-mappings/realm", user).retrieve().body(List.class);
        return roles.stream().map(role -> (String) ((Map<?, ?>) role).get("name")).toList();
    }
}
