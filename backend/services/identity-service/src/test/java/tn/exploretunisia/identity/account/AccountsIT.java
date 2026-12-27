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
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.web.client.RestClient;
import tn.exploretunisia.commons.security.ServiceToken;
import tn.exploretunisia.identity.account.application.AccountBlockSync;
import tn.exploretunisia.testsupport.TestInfrastructure;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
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
    private final RestClient keycloak = RestClient.builder()
            .baseUrl(TestInfrastructure.keycloakUrl() + "/admin/realms/explore-tunisia/users")
            .defaultHeaders(headers -> headers.setBearerAuth(new ServiceToken(TestInfrastructure.keycloakUrl()
                    + "/realms/explore-tunisia/protocol/openid-connect/token", "etx-identity", "dev-only-identity-secret").value()))
            .build();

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
