package tn.exploretunisia.identity.account.adapter.out.keycloak;

import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import tn.exploretunisia.commons.security.ServiceToken;
import tn.exploretunisia.identity.account.application.Accounts;
import tn.exploretunisia.identity.account.application.LoginServerUnavailableException;
import tn.exploretunisia.identity.provider.adapter.out.keycloak.KeycloakProperties;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.stream.Collectors;

@Component
class KeycloakAccounts implements Accounts {

    private static final Set<String> OUR_ROLES =
            Set.of("TRAVELER", "PROVIDER", "PARTNER", "STAFF", "MODERATOR", "SUPPORT", "FINANCE", "ADMIN", "SUPER_ADMIN");
    private static final ParameterizedTypeReference<Map<String, Object>> OBJECT = new ParameterizedTypeReference<>() {
    };

    private record User(UUID id, String username, String email, boolean emailVerified, boolean enabled, Long createdTimestamp) {

        /** Keycloak names the account of a client like this. People have their address as their name. */
        boolean isProgram() {
            return username.startsWith("service-account-") && email == null;
        }
    }

    private record Role(String name) {
    }

    private final RestClient http;
    private final ServiceToken token;

    KeycloakAccounts(KeycloakProperties properties) {
        SimpleClientHttpRequestFactory requests = new SimpleClientHttpRequestFactory();
        requests.setConnectTimeout(2_000);
        requests.setReadTimeout(5_000);
        this.token = new ServiceToken(properties.url() + "/realms/" + properties.realm() + "/protocol/openid-connect/token",
                properties.clientId(), properties.clientSecret());
        this.http = RestClient.builder().baseUrl(properties.url() + "/admin/realms/" + properties.realm())
                .requestFactory(requests).build();
    }

    @Override
    public Optional<Account> find(UUID id) {
        return missingIsEmpty(() -> {
            User user = get("/users/{id}", new ParameterizedTypeReference<>() {
            }, id);
            if (user.isProgram()) {
                return null;
            }
            List<Role> roles = get("/users/{id}/role-mappings/realm/composite", new ParameterizedTypeReference<>() {
            }, id);
            return new Account(user.id(), user.email(), user.emailVerified(), user.enabled(),
                    user.createdTimestamp() == null ? null : Instant.ofEpochMilli(user.createdTimestamp()),
                    roles.stream().map(Role::name).filter(OUR_ROLES::contains).collect(Collectors.toUnmodifiableSet()));
        });
    }

    @Override
    public Optional<UUID> findByEmail(String email) {
        return missingIsEmpty(() -> {
            // The address is a template variable, so that no character of it can change the question.
            List<User> found = get("/users?exact=true&max=2&email={email}", new ParameterizedTypeReference<>() {
            }, email);
            return found.stream().filter(user -> email.equalsIgnoreCase(user.email())).map(User::id).findFirst().orElse(null);
        });
    }

    @Override
    public void setEnabled(UUID id, boolean enabled) {
        missingIsEmpty(() -> {
            change(id, Map.of("enabled", enabled));
            if (!enabled) {
                http.post().uri("/users/{id}/logout", id).headers(headers -> headers.setBearerAuth(token.value()))
                        .retrieve().toBodilessEntity();
            }
            return id;
        });
    }

    @Override
    public void rename(UUID id, String firstName, String lastName) {
        Map<String, Object> names = new HashMap<>();
        if (firstName != null) {
            names.put("firstName", firstName);
        }
        if (lastName != null) {
            names.put("lastName", lastName);
        }
        missingIsEmpty(() -> {
            change(id, names);
            return id;
        });
    }

    @Override
    public void delete(UUID id) {
        missingIsEmpty(() -> {
            http.delete().uri("/users/{id}", id).headers(headers -> headers.setBearerAuth(token.value())).retrieve().toBodilessEntity();
            return id;
        });
    }

    /** Keycloak replaces the profile, so what it returned is sent back with these changes. */
    private void change(UUID id, Map<String, Object> changes) {
        Map<String, Object> user = get("/users/{id}", OBJECT, id);
        user.putAll(changes);
        // It keeps these when they are missing. Sending them could undo what happens at the same moment.
        List.of("emailVerified", "requiredActions", "attributes").forEach(user::remove);
        if (!changes.containsKey("enabled")) {
            user.remove("enabled");
        }
        http.put().uri("/users/{id}", id).headers(headers -> headers.setBearerAuth(token.value()))
                .contentType(MediaType.APPLICATION_JSON).body(user).retrieve().toBodilessEntity();
    }

    private <T> T get(String uri, ParameterizedTypeReference<T> type, Object variable) {
        T answer = http.get().uri(uri, variable).headers(headers -> headers.setBearerAuth(token.value())).retrieve().body(type);
        if (answer == null) {
            throw new RestClientException("The login server returned nothing");
        }
        return answer;
    }

    private static <T> Optional<T> missingIsEmpty(Supplier<T> question) {
        try {
            return Optional.ofNullable(question.get());
        } catch (HttpClientErrorException.NotFound ex) {
            return Optional.empty();
        } catch (RestClientException ex) {
            throw new LoginServerUnavailableException(ex);
        }
    }
}
