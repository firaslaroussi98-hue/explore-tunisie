package tn.exploretunisia.identity.account;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.RestClient;
import tn.exploretunisia.commons.security.ServiceToken;
import tn.exploretunisia.identity.account.application.AccountBlockSync;
import tn.exploretunisia.testsupport.TestInfrastructure;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Administrators find and block accounts of a real Keycloak with our realm. */
@SpringBootTest(properties = "etx.keycloak.sync-interval=PT1H")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Tag("integration")
@ExtendWith(OutputCaptureExtension.class)
class AccountsIT {

    private static final String USERS = "/api/v1/admin/users";

    @DynamicPropertySource
    static void infrastructure(DynamicPropertyRegistry registry) {
        TestInfrastructure.postgres(registry);
        TestInfrastructure.kafka(registry);
        registry.add("etx.keycloak.url", TestInfrastructure::keycloakUrl);
    }

    @Autowired
    private MockMvc http;
    @Autowired
    private JdbcClient jdbc;
    @Autowired
    private AccountBlockSync sync;

    private final UUID adminId = UUID.randomUUID();
    private final RequestPostProcessor admin = as(adminId, "ADMIN");
    private final RestClient keycloak = keycloak("/users");
    private final RestClient attacks = keycloak("/attack-detection/brute-force/users");

    @Test
    void onlyAdministratorsSeeAccounts() throws Exception {
        String path = USERS + "/" + UUID.randomUUID();
        http.perform(get(path)).andExpect(status().isUnauthorized());
        for (String role : List.of("MODERATOR", "SUPPORT", "FINANCE", "PROVIDER", "TRAVELER", "SERVICE")) {
            RequestPostProcessor who = as(UUID.randomUUID(), role);
            http.perform(get(path).with(who)).andExpect(status().isForbidden());
            send("/find", "{\"email\": \"a@example.test\"}", who).andExpect(status().isForbidden());
            send("/" + UUID.randomUUID() + "/block", "{\"reason\": \"x\"}", who).andExpect(status().isForbidden());
            send("/" + UUID.randomUUID() + "/unblock", "{\"reason\": \"x\"}", who).andExpect(status().isForbidden());
        }
    }

    @Test
    void anAccountIsFoundByItsWholeAddressOnly(CapturedOutput output) throws Exception {
        String email = "amel+" + UUID.randomUUID() + "@example.test";
        UUID id = register(email);
        find(email.toUpperCase()).andExpect(status().isOk()).andExpect(jsonPath("$.id").value(id.toString()));
        find(email.substring(3)).andExpect(status().isNotFound());
        find("nobody&max=1@example.test").andExpect(status().isNotFound());
        find("*").andExpect(status().isBadRequest());
        http.perform(get(USERS + "/" + id).with(admin)).andExpect(status().isOk()).andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.roles[0]").value("TRAVELER")).andExpect(jsonPath("$.roles.length()").value(1))
                .andExpect(jsonPath("$.staff").value(false)).andExpect(jsonPath("$.blocked").value(false));
        http.perform(get(USERS + "/" + UUID.randomUUID()).with(admin)).andExpect(status().isNotFound());
        assertThat(output.getAll()).doesNotContain(email);
    }

    @Test
    void theHotelOfAnAccountIsShown() throws Exception {
        String email = UUID.randomUUID() + "@example.test";
        UUID id = register(email);
        UUID partner = UUID.randomUUID();
        http.perform(post("/api/v1/users/register").contentType(MediaType.APPLICATION_JSON).content("{}")
                .with(jwt().jwt(token -> token.subject(id.toString()).claim("email", email).claim("email_verified", true).claim("given_name", "Amel").claim("family_name", "Test"))
                        .authorities(new SimpleGrantedAuthority("ROLE_TRAVELER")))).andExpect(status().isCreated());
        assertThat(jdbc.sql("""
                INSERT INTO partner_profile (id, user_profile_id, name, contact_email, phone, address, registration_number, status, code,
                                             submitted_at, created_at, updated_at, version)
                SELECT ?, id, 'Dar Amel', 'dar@example.test', '71', 'Rue 1', 'B1', 'ACTIVE', 'hhhh2222', now(), now(), now(), 0
                  FROM user_profile WHERE keycloak_user_id = ?""").params(partner, id).update()).isEqualTo(1);
        http.perform(get(USERS + "/" + id).with(admin)).andExpect(jsonPath("$.partner.id").value(partner.toString()))
                .andExpect(jsonPath("$.partner.name").value("Dar Amel")).andExpect(jsonPath("$.partner.status").value("ACTIVE"));
        send("/" + id + "/block", "{\"reason\": \"Fraud\"}", admin).andExpect(jsonPath("$.partner.status").value("ACTIVE"));
    }

    @Test
    void aBlockedAccountCannotSignInUntilItIsUnblocked() throws Exception {
        UUID id = register(UUID.randomUUID() + "@example.test");
        send("/" + id + "/block", "{\"reason\": \" \"}", admin).andExpect(status().isBadRequest());
        send("/" + id + "/unblock", "{\"reason\": \"x\"}", admin).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ACCOUNT_STATE_CONFLICT"));
        send("/" + id + "/block", "{\"reason\": \"Insults\"}", admin).andExpect(status().isOk())
                .andExpect(jsonPath("$.blocked").value(true)).andExpect(jsonPath("$.changing").value(true));
        send("/" + id + "/block", "{\"reason\": \"Twice\"}", admin).andExpect(status().isConflict());
        assertThat(user(id).get("enabled")).as("the job applies it").isEqualTo(true);

        sync.run();
        assertThat(user(id)).containsEntry("enabled", false).containsEntry("emailVerified", true).containsEntry("firstName", "Amel");
        assertThat(user(id).get("attributes")).isEqualTo(Map.of("provider_id", List.of("p1")));
        http.perform(get(USERS + "/" + id).with(admin)).andExpect(jsonPath("$.blocked").value(true))
                .andExpect(jsonPath("$.changing").value(false));

        send("/" + id + "/unblock", "{\"reason\": \"Mistake\"}", admin).andExpect(status().isOk());
        sync.run();
        assertThat(user(id).get("enabled")).isEqualTo(true);
        assertThat(jdbc.sql("SELECT action || ' ' || detail || ' ' || actor_id FROM audit_log WHERE target_id = ? ORDER BY occurred_at")
                .param(id.toString()).query(String.class).list())
                .containsExactly("USER_BLOCKED Insults " + adminId, "USER_UNBLOCKED Mistake " + adminId);
    }

    /** Keycloak locks the login for a while, which anybody can cause. It must not look like a decision of ours. */
    @Test
    void wrongPasswordsAreNotTakenForABlock() throws Exception {
        String email = UUID.randomUUID() + "@example.test";
        UUID id = register(email);
        keycloak.put().uri("/{id}/reset-password", id).contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("type", "password", "value", "Dev-password-1", "temporary", false)).retrieve().toBodilessEntity();
        var form = new LinkedMultiValueMap<String, String>();
        form.setAll(Map.of("grant_type", "password", "client_id", "admin-cli", "username", email, "password", "wrong"));
        await().atMost(Duration.ofSeconds(30)).until(() -> {
            RestClient.create(TestInfrastructure.keycloakUrl() + "/realms/explore-tunisia/protocol/openid-connect/token").post()
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED).body(form).retrieve()
                    .onStatus(HttpStatusCode::isError, (request, response) -> { }).toBodilessEntity();
            Map<String, Object> failures = attacks.get().uri("/{id}", id).retrieve().body(new ParameterizedTypeReference<>() {
            });
            return failures.get("disabled").equals(true);
        });
        http.perform(get(USERS + "/" + id).with(admin)).andExpect(jsonPath("$.blocked").value(false));
        send("/" + id + "/block", "{\"reason\": \"Insults\"}", admin).andExpect(status().isOk());
        sync.run();
        http.perform(get(USERS + "/" + id).with(admin)).andExpect(jsonPath("$.blocked").value(true))
                .andExpect(jsonPath("$.changing").value(false));
        // The lock ends; the block does not.
        attacks.delete().uri("/{id}", id).retrieve().toBodilessEntity();
        assertThat(user(id).get("enabled")).isEqualTo(false);
    }

    @Test
    void somebodyWhoJoinsTheStaffMeanwhileIsNotBlocked() throws Exception {
        UUID id = register(UUID.randomUUID() + "@example.test");
        send("/" + id + "/block", "{\"reason\": \"Mistake\"}", admin).andExpect(status().isOk());
        List<Map<String, Object>> roles = keycloak.get().uri("/{id}/role-mappings/realm/available", id).retrieve()
                .body(new ParameterizedTypeReference<>() {
                });
        keycloak.post().uri("/{id}/role-mappings/realm", id).contentType(MediaType.APPLICATION_JSON)
                .body(roles.stream().filter(role -> role.get("name").equals("SUPPORT")).toList()).retrieve().toBodilessEntity();
        sync.run();
        assertThat(user(id).get("enabled")).isEqualTo(true);
        http.perform(get(USERS + "/" + id).with(admin)).andExpect(jsonPath("$.blocked").value(false))
                .andExpect(jsonPath("$.changing").value(false)).andExpect(jsonPath("$.staff").value(true));
    }

    @Test
    void nobodyOfTheStaffAndNoProgramCanBeBlocked() throws Exception {
        for (String name : List.of("admin1", "moderator1", "support1", "finance1")) {
            UUID id = byName(name);
            http.perform(get(USERS + "/" + id).with(admin)).andExpect(jsonPath("$.staff").value(true));
            send("/" + id + "/block", "{\"reason\": \"x\"}", admin).andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("STAFF_ACCOUNT"));
        }
        send("/" + byName("service-account-etx-service") + "/block", "{\"reason\": \"x\"}", admin).andExpect(status().isNotFound());
        assertThat(jdbc.sql("SELECT count(*) FROM audit_log WHERE action = 'USER_BLOCKED' AND detail = 'x'")
                .query(Long.class).single()).isZero();
    }

    private static RestClient keycloak(String path) {
        return RestClient.builder().baseUrl(TestInfrastructure.keycloakUrl() + "/admin/realms/explore-tunisia" + path)
                .defaultHeaders(headers -> headers.setBearerAuth(new ServiceToken(TestInfrastructure.keycloakUrl()
                        + "/realms/explore-tunisia/protocol/openid-connect/token", "etx-identity", "dev-only-identity-secret").value()))
                .build();
    }

    private ResultActions find(String email) throws Exception {
        return send("/find", "{\"email\": \"" + email + "\"}", admin);
    }

    private ResultActions send(String path, String body, RequestPostProcessor who) throws Exception {
        return http.perform(post(USERS + path).with(who).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private UUID register(String email) {
        String location = keycloak.post().contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("username", email, "email", email, "emailVerified", true, "enabled", true, "firstName", "Amel",
                        "lastName", "Test", "attributes", Map.of("provider_id", List.of("p1"))))
                .retrieve().toBodilessEntity().getHeaders().getLocation().getPath();
        return UUID.fromString(location.substring(location.lastIndexOf('/') + 1));
    }

    private Map<String, Object> user(UUID id) {
        return keycloak.get().uri("/{id}", id).retrieve().body(new ParameterizedTypeReference<>() {
        });
    }

    private UUID byName(String username) {
        List<Map<String, Object>> found = keycloak.get().uri("?exact=true&username={name}", username).retrieve()
                .body(new ParameterizedTypeReference<>() {
                });
        return UUID.fromString((String) found.getFirst().get("id"));
    }

    private static RequestPostProcessor as(UUID user, String role) {
        return jwt().jwt(token -> token.subject(user.toString())).authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }
}
