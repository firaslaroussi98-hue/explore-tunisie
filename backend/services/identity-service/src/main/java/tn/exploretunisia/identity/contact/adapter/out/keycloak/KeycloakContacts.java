package tn.exploretunisia.identity.contact.adapter.out.keycloak;

import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import tn.exploretunisia.commons.security.ServiceToken;
import tn.exploretunisia.identity.contact.application.Contacts;
import tn.exploretunisia.identity.provider.adapter.out.keycloak.KeycloakProperties;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Component
class KeycloakContacts implements Contacts {

    private static final Set<String> LANGUAGES = Set.of("fr", "ar", "en");

    /** Only what is needed of a Keycloak user. */
    private record User(String email, boolean emailVerified, boolean enabled, Map<String, List<String>> attributes) {
    }

    private static final int MOST_STAFF = 100;

    private record Member(UUID id, boolean emailVerified, boolean enabled) {
    }

    private final RestClient http;
    private final ServiceToken token;

    KeycloakContacts(KeycloakProperties properties) {
        SimpleClientHttpRequestFactory requests = new SimpleClientHttpRequestFactory();
        requests.setConnectTimeout(2_000);
        requests.setReadTimeout(5_000);
        this.http = RestClient.builder().baseUrl(properties.url() + "/admin/realms/" + properties.realm())
                .requestFactory(requests).build();
        this.token = new ServiceToken(properties.url() + "/realms/" + properties.realm() + "/protocol/openid-connect/token",
                properties.clientId(), properties.clientSecret());
    }

    @Override
    public Optional<Contact> find(UUID userId, boolean alsoShut) {
        User user;
        try {
            user = http.get().uri("/users/{id}", userId).headers(headers -> headers.setBearerAuth(token.value()))
                    .retrieve().body(User.class);
        } catch (HttpClientErrorException.NotFound ex) {
            return Optional.empty();
        }
        if (user == null || !user.enabled() && !alsoShut || !user.emailVerified() || user.email() == null) {
            return Optional.empty();
        }
        return Optional.of(new Contact(user.email(), language(user.attributes())));
    }

    @Override
    public List<UUID> membersOf(String role) {
        Member[] members = http.get().uri("/roles/{role}/users?max={most}", role, MOST_STAFF)
                .headers(headers -> headers.setBearerAuth(token.value())).retrieve().body(Member[].class);
        return Arrays.stream(Objects.requireNonNull(members)).filter(member -> member.enabled() && member.emailVerified())
                .map(Member::id).toList();
    }

    private static String language(Map<String, List<String>> attributes) {
        List<String> chosen = attributes == null ? null : attributes.get("locale");
        return chosen == null || chosen.isEmpty() || !LANGUAGES.contains(chosen.getFirst()) ? null : chosen.getFirst();
    }
}
