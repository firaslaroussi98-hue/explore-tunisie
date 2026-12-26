package tn.exploretunisia.identity.provider.adapter.out.keycloak;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import tn.exploretunisia.identity.provider.application.ProviderAccess;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Changes users in Keycloak with an account that may only manage users. This class is the only place
 * that uses it, and the role {@code PROVIDER} is the only one it ever gives or takes.
 */
@Component
@EnableConfigurationProperties(KeycloakProperties.class)
class KeycloakProviderAccess implements ProviderAccess {

    private static final Logger log = LoggerFactory.getLogger(KeycloakProviderAccess.class);
    private static final String ROLE = "PROVIDER";
    private static final String ATTRIBUTE = "provider_id";
    private static final ParameterizedTypeReference<Map<String, Object>> OBJECT = new ParameterizedTypeReference<>() {
    };
    private static final ParameterizedTypeReference<List<Map<String, Object>>> LIST = new ParameterizedTypeReference<>() {
    };

    private final KeycloakProperties properties;
    private final RestClient http;

    KeycloakProviderAccess(KeycloakProperties properties) {
        this.properties = properties;
        SimpleClientHttpRequestFactory requests = new SimpleClientHttpRequestFactory();
        requests.setConnectTimeout(2000);
        requests.setReadTimeout(5000);
        this.http = RestClient.builder().baseUrl(properties.url()).requestFactory(requests).build();
    }

    @Override
    public void grant(UUID user, UUID providerId) {
        RestClient admin = admin(user);
        Map<String, Object> representation = user(admin, user);
        if (representation == null) {
            return;
        }
        // Keycloak replaces the profile, so what it returned is sent back. It keeps these fields when they
        // are missing; sending them could undo what an administrator does at the same moment.
        List.of("enabled", "emailVerified", "requiredActions").forEach(representation::remove);
        Map<String, Object> attributes = new HashMap<>();
        if (representation.get("attributes") instanceof Map<?, ?> existing) {
            existing.forEach((name, value) -> attributes.put((String) name, value));
        }
        attributes.put(ATTRIBUTE, List.of(providerId.toString()));
        representation.put("attributes", attributes);
        admin.put().contentType(MediaType.APPLICATION_JSON).body(representation).retrieve().toBodilessEntity();

        List<Map<String, Object>> missing = provider(admin, "/role-mappings/realm/available");
        if (!missing.isEmpty()) {
            admin.post().uri("/role-mappings/realm").contentType(MediaType.APPLICATION_JSON).body(missing)
                    .retrieve().toBodilessEntity();
        }
    }

    @Override
    public void revoke(UUID user) {
        RestClient admin = admin(user);
        if (user(admin, user) == null) {
            return;
        }
        List<Map<String, Object>> assigned = provider(admin, "/role-mappings/realm");
        if (!assigned.isEmpty()) {
            admin.method(HttpMethod.DELETE).uri("/role-mappings/realm").contentType(MediaType.APPLICATION_JSON)
                    .body(assigned).retrieve().toBodilessEntity();
        }
        admin.post().uri("/logout").retrieve().toBodilessEntity();
    }

    /** Null when the account no longer exists: then there is no access to change. */
    private Map<String, Object> user(RestClient admin, UUID user) {
        try {
            return admin.get().retrieve().body(OBJECT);
        } catch (HttpClientErrorException.NotFound ex) {
            log.warn("User {} no longer exists in Keycloak", user);
            return null;
        }
    }

    private static List<Map<String, Object>> provider(RestClient admin, String path) {
        List<Map<String, Object>> roles = admin.get().uri(path).retrieve().body(LIST);
        if (roles == null) {
            throw new IllegalStateException("Keycloak returned no role list");
        }
        return roles.stream().filter(role -> ROLE.equals(role.get("name"))).toList();
    }

    /** A client for this one user, with a fresh token: decisions are rare. */
    private RestClient admin(UUID user) {
        var form = new LinkedMultiValueMap<String, String>();
        form.add("grant_type", "client_credentials");
        form.add("client_id", properties.clientId());
        form.add("client_secret", properties.clientSecret());
        Map<String, Object> token = http.post()
                .uri("/realms/{realm}/protocol/openid-connect/token", properties.realm())
                .contentType(MediaType.APPLICATION_FORM_URLENCODED).body(form).retrieve().body(OBJECT);
        if (token == null || !(token.get("access_token") instanceof String accessToken)) {
            throw new IllegalStateException("Keycloak returned no token");
        }
        return http.mutate()
                .baseUrl(properties.url() + "/admin/realms/" + properties.realm() + "/users/" + user)
                .defaultHeaders(headers -> headers.setBearerAuth(accessToken))
                .build();
    }
}
