package tn.exploretunisia.identity.contact.adapter.out.keycloak;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;
import tn.exploretunisia.commons.security.ServiceToken;
import tn.exploretunisia.identity.contact.application.Contacts.Contact;
import tn.exploretunisia.identity.provider.adapter.out.keycloak.KeycloakProperties;
import tn.exploretunisia.testsupport.TestInfrastructure;

import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** Against a real Keycloak with our realm. */
@Tag("integration")
class KeycloakContactsIT {

    private static final String URL = TestInfrastructure.keycloakUrl();
    private static final String TOKENS = URL + "/realms/explore-tunisia/protocol/openid-connect/token";

    private final KeycloakContacts contacts = new KeycloakContacts(
            new KeycloakProperties(URL, "explore-tunisia", "etx-identity", "dev-only-identity-secret"));
    private final RestClient admin = RestClient.builder().baseUrl(URL + "/admin/realms/explore-tunisia")
            .defaultHeaders(headers -> headers.setBearerAuth(
                    new ServiceToken(TOKENS, "etx-identity", "dev-only-identity-secret").value())).build();

    @Test
    void onlyAVerifiedAddressOfAnOpenAccountIsGiven() {
        String email = UUID.randomUUID() + "@example.test";
        assertThat(contacts.find(user(email, true, true, Map.of("locale", List.of("ar"))), false)).contains(new Contact(email, "ar"));
        String other = UUID.randomUUID() + "@example.test";
        assertThat(contacts.find(user(other, true, true, Map.of()), false)).contains(new Contact(other, null));
        assertThat(contacts.find(user(UUID.randomUUID() + "@example.test", false, true, Map.of()), false)).isEmpty();
        assertThat(contacts.find(user(UUID.randomUUID() + "@example.test", true, false, Map.of()), false)).isEmpty();
        assertThat(contacts.find(UUID.randomUUID(), false)).isEmpty();
        String shut = UUID.randomUUID() + "@example.test";
        assertThat(contacts.find(user(shut, true, false, Map.of()), true)).contains(new Contact(shut, null));
    }

    /** Our realm has one person for each role; the account of this service may ask for them. */
    @Test
    void theMembersOfARoleAreFound() {
        assertThat(contacts.membersOf("FINANCE")).isNotEmpty().doesNotHaveDuplicates()
                .allSatisfy(member -> assertThat(contacts.find(member, false)).isPresent())
                .doesNotContainAnyElementsOf(contacts.membersOf("SUPPORT"));
    }

    /** The realm gives notification-service what it needs to call us, and no staff role. */
    @Test
    void theAccountOfNotificationServiceMayOnlyReadContacts() {
        String token = new ServiceToken(TOKENS, "etx-notification", "dev-only-notification-secret").value();
        String claims = new String(Base64.getUrlDecoder().decode(token.split("\\.")[1]));
        assertThat(claims).contains("CONTACT_READER", "explore-tunisia-api")
                .doesNotContain("ADMIN", "STAFF", "\"SERVICE\"", "manage-users");
    }

    private UUID user(String email, boolean verified, boolean enabled, Map<String, Object> attributes) {
        String location = admin.post().uri("/users").contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("username", email, "email", email, "emailVerified", verified, "enabled", enabled,
                        "firstName", "Amel", "lastName", "Test", "attributes", attributes))
                .retrieve().toBodilessEntity().getHeaders().getLocation().getPath();
        return UUID.fromString(location.substring(location.lastIndexOf('/') + 1));
    }
}
