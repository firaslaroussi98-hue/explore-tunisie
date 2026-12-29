package tn.exploretunisia.identity.partner;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import tn.exploretunisia.testsupport.TestInfrastructure;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Without a setting that opens them, as in production until the lawyer has answered. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Tag("integration")
class PartnersClosedIT {

    @DynamicPropertySource
    static void infrastructure(DynamicPropertyRegistry registry) {
        TestInfrastructure.postgres(registry);
        TestInfrastructure.kafka(registry);
    }

    @Autowired
    private MockMvc http;
    @Autowired
    private JdbcClient jdbc;

    @Test
    void nobodyCanApplyOrBeAcceptedAndNoLinkWorks() throws Exception {
        UUID user = UUID.randomUUID();
        var me = jwt().jwt(token -> token.subject(user.toString()).claim("email", user + "@example.test").claim("email_verified", true))
                .authorities(new SimpleGrantedAuthority("ROLE_TRAVELER"));
        var staff = jwt().jwt(token -> token.subject(UUID.randomUUID().toString())).authorities(new SimpleGrantedAuthority("ROLE_MODERATOR"));
        http.perform(get("/api/v1/me/partner-application").with(me)).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("PARTNERS_NOT_OPEN"));
        http.perform(put("/api/v1/me/partner-application").with(me).contentType(MediaType.APPLICATION_JSON).content("""
                {"name": "Dar", "contactEmail": "d@example.test", "phone": "1", "address": "x", "registrationNumber": "B"}"""))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("PARTNERS_NOT_OPEN"));

        UUID waiting = partner("SUBMITTED", null);
        http.perform(post("/api/v1/admin/partners/" + waiting + "/accept").with(staff).contentType(MediaType.APPLICATION_JSON)
                .content("{\"version\": 0}")).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("PARTNERS_NOT_OPEN"));
        UUID active = partner("ACTIVE", "zzzzzzzz");
        http.perform(get("/api/v1/partners/zzzzzzzz")).andExpect(status().isNotFound());
        http.perform(post("/api/v1/admin/partners/" + active + "/suspend").with(staff).contentType(MediaType.APPLICATION_JSON)
                .content("{\"reason\": \"x\"}")).andExpect(status().isOk());
        http.perform(post("/api/v1/admin/partners/" + active + "/reactivate").with(staff)).andExpect(status().isConflict());
        assertThat(jdbc.sql("SELECT status FROM partner_profile WHERE id = ?").param(active).query(String.class).single()).isEqualTo("SUSPENDED");
    }

    private UUID partner(String state, String code) {
        UUID profile = UUID.randomUUID();
        UUID partner = UUID.randomUUID();
        jdbc.sql("INSERT INTO user_profile (id, keycloak_user_id, email, created_at, updated_at, valid_from, version) "
                + "VALUES (?, ?, ?, now(), now(), now(), 0)").params(profile, UUID.randomUUID(), profile + "@example.test").update();
        jdbc.sql("INSERT INTO partner_profile (id, user_profile_id, name, contact_email, phone, address, registration_number, status, code, "
                        + "submitted_at, created_at, updated_at, version) VALUES (?, ?, 'Dar', 'd@example.test', '1', 'x', 'B', ?, ?, now(), now(), now(), 0)")
                .params(partner, profile, state, code).update();
        return partner;
    }
}
