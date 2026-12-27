package tn.exploretunisia.identity.contact.adapter.out.keycloak;

import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import tn.exploretunisia.commons.security.ServiceToken;
import tn.exploretunisia.identity.contact.application.Contacts;
import tn.exploretunisia.identity.provider.adapter.out.keycloak.KeycloakProperties;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Component
class KeycloakContacts implements Contacts {

    private static final Set<String> LANGUAGES = Set.of("fr", "ar", "en");

    /** Only what is needed of a Keycloak user. */
    private record User(String email, boolean emailVerified, boolean enabled, Map<String, List<String>> attributes) {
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

    private static String language(Map<String, List<String>> attributes) {
        List<String> chosen = attributes == null ? null : attributes.get("locale");
        return chosen == null || chosen.isEmpty() || !LANGUAGES.contains(chosen.getFirst()) ? null : chosen.getFirst();
    }
}
