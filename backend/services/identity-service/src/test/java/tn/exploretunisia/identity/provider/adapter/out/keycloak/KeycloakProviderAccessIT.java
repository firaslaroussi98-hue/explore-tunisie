package tn.exploretunisia.identity.provider.adapter.out.keycloak;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import tn.exploretunisia.testsupport.TestInfrastructure;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Against a real Keycloak with our realm: the restricted account can do its work, and not more. */
@Tag("integration")
class KeycloakProviderAccessIT {

    private final KeycloakProperties properties = new KeycloakProperties(TestInfrastructure.keycloakUrl(),
            "explore-tunisia", "etx-identity", "dev-only-identity-secret");
    private final KeycloakProviderAccess access = new KeycloakProviderAccess(properties);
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
    void theRoleAndTheProviderAreGivenAndTheRoleIsTakenAway() {
        UUID provider = UUID.randomUUID();
        access.grant(user, provider);
        access.grant(user, provider);
        assertThat(roles()).contains("PROVIDER");
        Map<?, ?> found = admin.get().uri("/users/{id}", user).retrieve().body(Map.class);
        assertThat(((Map<?, ?>) found.get("attributes")).get("provider_id")).isEqualTo(List.of(provider.toString()));
        assertThat(found.get("firstName")).as("nothing else changes").isEqualTo("Amel");
        assertThat(found.get("emailVerified")).isEqualTo(true);

        access.revoke(user);
        access.revoke(user);
        assertThat(roles()).doesNotContain("PROVIDER");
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
    void aDeletedAccountIsNotAnError() {
        access.grant(UUID.randomUUID(), UUID.randomUUID());
        access.revoke(UUID.randomUUID());
    }

    @Test
    void theAccountCannotChangeTheRealmOrItsApplications() {
        assertThatThrownBy(() -> admin.put().uri("").contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("realm", "explore-tunisia")).retrieve().toBodilessEntity())
                .isInstanceOf(HttpClientErrorException.Forbidden.class);
        assertThatThrownBy(() -> admin.post().uri("/clients").contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("clientId", "x")).retrieve().toBodilessEntity())
                .isInstanceOf(HttpClientErrorException.Forbidden.class);
    }

    private List<String> roles() {
        List<?> roles = admin.get().uri("/users/{id}/role-mappings/realm", user).retrieve().body(List.class);
        return roles.stream().map(role -> (String) ((Map<?, ?>) role).get("name")).toList();
    }
}
