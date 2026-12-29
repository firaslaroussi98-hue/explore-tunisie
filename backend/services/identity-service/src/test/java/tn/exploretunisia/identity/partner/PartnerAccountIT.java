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
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import tn.exploretunisia.identity.partner.application.PartnerAccess;
import tn.exploretunisia.identity.partner.application.PartnerAccessSync;
import tn.exploretunisia.testsupport.TestInfrastructure;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.matchesPattern;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** A hotel asks to become a partner, the team decides, and the login server follows. */
@SpringBootTest(properties = "etx.partners.enabled=true")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Tag("integration")
class PartnerAccountIT {

    private static final String MINE = "/api/v1/me/partner-application";
    private static final String STAFF = "/api/v1/admin/partners";

    @DynamicPropertySource
    static void infrastructure(DynamicPropertyRegistry registry) {
        TestInfrastructure.postgres(registry);
        TestInfrastructure.kafka(registry);
    }

    @MockitoBean
    private PartnerAccess keycloak;
    @Autowired
    private PartnerAccessSync sync;
    @Autowired
    private MockMvc http;
    @Autowired
    private JdbcClient jdbc;

    private final UUID person = UUID.randomUUID();
    private final UUID moderator = UUID.randomUUID();
    private final RequestPostProcessor hotel = as(person, "TRAVELER");
    private final RequestPostProcessor staff = as(moderator, "MODERATOR");

    @Test
    void aHotelAppliesIsAcceptedAndGetsItsLink() throws Exception {
        http.perform(get(MINE).with(hotel)).andExpect(status().isNotFound());
        apply(hotel, "Dar Yasmine").andExpect(status().isOk()).andExpect(jsonPath("$.status").value("SUBMITTED"))
                .andExpect(jsonPath("$.code").doesNotExist());
        UUID partner = partner();
        http.perform(get(STAFF + "?size=50").with(staff)).andExpect(jsonPath("$.items[*].id", hasItem(partner.toString())));
        decide(partner, "accept", null, staff).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("ACTIVE"));

        http.perform(get(MINE).with(hotel)).andExpect(jsonPath("$.code").value(matchesPattern("[a-z2-9]{8}")));
        assertThat(audited("PARTNER_ACCEPTED", partner)).isOne();
        assertThat(events(partner)).containsExactly("partner.accepted.v1 ACTIVE Dar Yasmine");
        assertThat(payloads(partner)).as("other services get no contact details").allSatisfy(payload ->
                assertThat(payload).contains(code(partner), person.toString()).doesNotContain("yasmine@example.test", "+21671", "B123"));
        http.perform(get("/api/v1/partners/" + code(partner))).andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Dar Yasmine")).andExpect(jsonPath("$.length()").value(1));
        sync.run();
        verify(keycloak).grant(person, partner);
        assertThat(pending(partner)).isFalse();
    }

    @Test
    void aRefusedHotelReadsWhyAndMayAskAgain() throws Exception {
        apply(hotel, "Dar X");
        UUID partner = partner();
        http.perform(post(STAFF + "/" + partner + "/refuse").with(staff).contentType(MediaType.APPLICATION_JSON)
                .content("{\"version\": 0, \"reason\": \" \"}")).andExpect(status().isBadRequest());
        decide(partner, "refuse", "The number is not in the register", staff).andExpect(status().isOk());
        http.perform(get(MINE).with(hotel)).andExpect(jsonPath("$.status").value("REFUSED"))
                .andExpect(jsonPath("$.reason").value("The number is not in the register"));
        assertThat(jdbc.sql("SELECT coalesce(detail, '') FROM audit_log WHERE target_id = ?").param(partner.toString())
                .query(String.class).list()).as("a log could never forget the reason").containsExactly("");

        apply(hotel, "Dar X").andExpect(jsonPath("$.status").value("SUBMITTED")).andExpect(jsonPath("$.reason").doesNotExist());
        assertThat(partner()).isEqualTo(partner);
        decide(partner, "accept", null, staff).andExpect(status().isOk());
    }

    @Test
    void theTeamDecidesAboutWhatItRead() throws Exception {
        apply(hotel, "Dar One");
        UUID partner = partner();
        long read = version(partner);
        apply(hotel, "Dar Two");
        http.perform(post(STAFF + "/" + partner + "/accept").with(staff).contentType(MediaType.APPLICATION_JSON)
                .content("{\"version\": " + read + "}")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONCURRENT_MODIFICATION"));
        decide(partner, "accept", null, staff).andExpect(status().isOk());
        decide(partner, "refuse", "Too late", staff).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("PARTNER_STATE_CONFLICT"));
    }

    @Test
    void nobodyDecidesAboutTheirOwnHotel() throws Exception {
        RequestPostProcessor both = as(person, "TRAVELER", "MODERATOR");
        apply(both, "Dar Mine");
        UUID partner = partner();
        for (String decision : List.of("accept", "refuse")) {
            decide(partner, decision, "x", both).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("OWN_APPLICATION"));
        }
        decide(partner, "accept", null, staff).andExpect(status().isOk());
        suspend(partner, "x", both).andExpect(status().isConflict());
        suspend(partner, "x", staff).andExpect(status().isOk());
        reactivate(partner, both).andExpect(status().isConflict());
    }

    @Test
    void aSuspendedHotelLosesItsLinkAndItsAccessAndKeepsItsCode() throws Exception {
        UUID partner = accepted("Dar Pause");
        String code = code(partner);
        suspend(partner, " ", staff).andExpect(status().isBadRequest());
        suspend(partner, "Bookings with other accounts", staff).andExpect(status().isOk());
        http.perform(get("/api/v1/partners/" + code)).andExpect(status().isNotFound());
        http.perform(get(MINE).with(hotel)).andExpect(jsonPath("$.status").value("SUSPENDED"))
                .andExpect(jsonPath("$.reason").value("Bookings with other accounts"));
        apply(hotel, "Dar New").andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("PARTNER_STATE_CONFLICT"));
        sync.run();
        verify(keycloak).revoke(person);

        reactivate(partner, staff).andExpect(status().isOk());
        assertThat(code(partner)).as("the printed QR codes work again").isEqualTo(code);
        assertThat(events(partner)).containsExactly("partner.accepted.v1 ACTIVE Dar Pause", "partner.suspended.v1 SUSPENDED Dar Pause",
                "partner.reactivated.v1 ACTIVE Dar Pause");
        assertThat(versions(partner)).isSorted().doesNotHaveDuplicates();
    }

    @Test
    void oneAccountIsNeverBothAProviderAndAPartner() throws Exception {
        apply(hotel, "Dar Both");
        saveProvider(hotel).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("ALREADY_PARTNER"));
        decide(partner(), "refuse", "No", staff);
        saveProvider(hotel).andExpect(status().isOk());
        // A draft binds nobody.
        apply(hotel, "Dar Both").andExpect(status().isOk());
        http.perform(post("/api/v1/me/provider-application/submit").with(hotel)).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ALREADY_PARTNER"));

        for (String state : List.of("SUBMITTED", "CHANGES_REQUESTED")) {
            UUID id = UUID.randomUUID();
            RequestPostProcessor other = as(id, "TRAVELER");
            saveProvider(other);
            jdbc.sql("UPDATE provider_application SET status = ?, decision_reason = 'x' WHERE provider_profile_id = (SELECT p.id FROM provider_profile p "
                    + "JOIN user_profile u ON u.id = p.user_profile_id WHERE u.keycloak_user_id = ?)").params(state, id).update();
            apply(other, "Dar").andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("ALREADY_PROVIDER"));
        }
        for (String state : List.of("ACTIVE", "SUSPENDED", "CLOSED")) {
            UUID id = UUID.randomUUID();
            RequestPostProcessor other = as(id, "TRAVELER");
            saveProvider(other);
            jdbc.sql("UPDATE provider_profile SET status = ?, approved_at = now() WHERE user_profile_id = (SELECT id FROM user_profile WHERE keycloak_user_id = ?)")
                    .params(state, id).update();
            apply(other, "Dar").andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("ALREADY_PROVIDER"));
        }
    }

    /** Two tabs: whichever comes second must see the first. */
    @Test
    void bothRequestsAtTheSameTimeLeaveOnlyOne() throws Exception {
        for (int round = 0; round < 10; round++) {
            UUID id = UUID.randomUUID();
            RequestPostProcessor other = as(id, "TRAVELER");
            saveProvider(other);
            // Everything but the last step, with documents as if they had been checked.
            jdbc.sql("""
                    INSERT INTO provider_document (id, application_id, type, status, upload_key, object_key, content_type, size_bytes, created_at, version)
                    SELECT gen_random_uuid(), a.id, t.type, 'READY', gen_random_uuid()::text, gen_random_uuid()::text, 'application/pdf', 1, now(), 0
                      FROM provider_application a JOIN provider_profile p ON p.id = a.provider_profile_id
                      JOIN user_profile u ON u.id = p.user_profile_id CROSS JOIN (VALUES ('IDENTITY'), ('BUSINESS_REGISTRATION')) t(type)
                     WHERE u.keycloak_user_id = ?""").param(id).update();
            CyclicBarrier together = new CyclicBarrier(2);
            Callable<Integer> asPartner = () -> {
                together.await();
                return apply(other, "Dar").andReturn().getResponse().getStatus();
            };
            Callable<Integer> asProvider = () -> {
                together.await();
                return http.perform(post("/api/v1/me/provider-application/submit").with(other)).andReturn().getResponse().getStatus();
            };
            try (var threads = Executors.newFixedThreadPool(2)) {
                var first = threads.submit(asPartner);
                var second = threads.submit(asProvider);
                assertThat(List.of(first.get(), second.get())).containsExactlyInAnyOrder(200, 409);
            }
        }
    }

    @Test
    void aPartnerCorrectsTheContactDetailsButNotTheName() throws Exception {
        UUID partner = accepted("Dar Contact");
        RequestPostProcessor me = as(person, "TRAVELER", "PARTNER");
        http.perform(patch("/api/v1/partner/profile").with(me).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"Ministry\", \"contactEmail\": \"New@example.test\", \"phone\": \"+21622\", \"address\": \"Here\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Dar Contact")).andExpect(jsonPath("$.contactEmail").value("new@example.test"));
        http.perform(patch("/api/v1/partner/profile").with(hotel).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
        suspend(partner, "x", staff);
        // The token still has the role for some minutes.
        http.perform(patch("/api/v1/partner/profile").with(me).contentType(MediaType.APPLICATION_JSON)
                .content("{\"contactEmail\": \"a@example.test\", \"phone\": \"1\", \"address\": \"x\"}")).andExpect(status().isConflict());
        assertThat(jdbc.sql("SELECT count(*) FROM record_history WHERE data::text ~ 'yasmine@|Dar Contact|\\+21671|B123'")
                .query(Long.class).single()).as("the history never keeps details of a person").isZero();
    }

    @Test
    void theLoginServerIsAskedAgainWhenItIsDownOrWhenTheDecisionChangedMeanwhile() throws Exception {
        UUID partner = accepted("Dar Sync");
        doThrow(new IllegalStateException("down")).when(keycloak).grant(any(), any());
        sync.run();
        assertThat(pending(partner)).isTrue();
        doAnswer(call -> {
            suspend(partner, "x", staff);
            jdbc.sql("UPDATE partner_profile SET access_pending = false WHERE id = ?").param(partner).update();
            return null;
        }).when(keycloak).grant(person, partner);
        sync.run();
        assertThat(pending(partner)).as("our grant came last").isTrue();
        doNothing().when(keycloak).grant(any(), any());
        sync.run();
        verify(keycloak).revoke(person);
        assertThat(pending(partner)).isFalse();
    }

    @Test
    void unknownAndWaitingHotelsHaveNoPublicPage() throws Exception {
        apply(hotel, "Dar Hidden");
        for (String code : List.of("aaaaaaaa", "x", partner().toString())) {
            http.perform(get("/api/v1/partners/" + code)).andExpect(status().isNotFound());
        }
        http.perform(get(STAFF + "?status=ACTIVE&size=50").with(staff)).andExpect(jsonPath("$.items[*].id", not(hasItem(partner().toString()))));
        http.perform(get(STAFF + "/" + UUID.randomUUID()).with(staff)).andExpect(status().isNotFound());
    }

    private UUID accepted(String name) throws Exception {
        apply(hotel, name).andExpect(status().isOk());
        UUID partner = partner();
        decide(partner, "accept", null, staff).andExpect(status().isOk());
        return partner;
    }

    private ResultActions apply(RequestPostProcessor who, String name) throws Exception {
        return http.perform(put(MINE).with(who).contentType(MediaType.APPLICATION_JSON).content("""
                {"name": "%s", "contactEmail": "yasmine@example.test", "phone": "+21671000000", "address": "Rue", "registrationNumber": "B123"}"""
                .formatted(name)));
    }

    private ResultActions saveProvider(RequestPostProcessor who) throws Exception {
        return http.perform(put("/api/v1/me/provider-application").with(who).contentType(MediaType.APPLICATION_JSON).content("""
                {"businessName": "Voiles", "contactEmail": "c@example.test", "phone": "+21600000000", "address": "Port",
                 "registrationNumber": "1", "description": "", "offersSeaActivities": false}"""));
    }

    private ResultActions decide(UUID partner, String decision, String reason, RequestPostProcessor who) throws Exception {
        return http.perform(post(STAFF + "/" + partner + "/" + decision).with(who).contentType(MediaType.APPLICATION_JSON)
                .content("{\"version\": " + version(partner) + (reason == null ? "}" : ", \"reason\": \"" + reason + "\"}")));
    }

    private ResultActions suspend(UUID partner, String reason, RequestPostProcessor who) throws Exception {
        return http.perform(post(STAFF + "/" + partner + "/suspend").with(who).contentType(MediaType.APPLICATION_JSON)
                .content("{\"reason\": \"" + reason + "\"}"));
    }

    private ResultActions reactivate(UUID partner, RequestPostProcessor who) throws Exception {
        return http.perform(post(STAFF + "/" + partner + "/reactivate").with(who));
    }

    private UUID partner() {
        return jdbc.sql("SELECT p.id FROM partner_profile p JOIN user_profile u ON u.id = p.user_profile_id WHERE u.keycloak_user_id = ?")
                .param(person).query(UUID.class).single();
    }

    private long version(UUID partner) {
        return jdbc.sql("SELECT version FROM partner_profile WHERE id = ?").param(partner).query(Long.class).single();
    }

    private String code(UUID partner) {
        return jdbc.sql("SELECT code FROM partner_profile WHERE id = ?").param(partner).query(String.class).single();
    }

    private boolean pending(UUID partner) {
        return jdbc.sql("SELECT access_pending FROM partner_profile WHERE id = ?").param(partner).query(Boolean.class).single();
    }

    private long audited(String action, UUID partner) {
        return jdbc.sql("SELECT count(*) FROM audit_log WHERE action = ? AND target_id = ? AND actor_id = ?")
                .params(action, partner.toString(), moderator).query(Long.class).single();
    }

    private List<String> events(UUID partner) {
        return jdbc.sql("SELECT concat_ws(' ', event_type, payload::json->'payload'->>'status', payload::json->'payload'->>'name') "
                        + "FROM outbox_event WHERE topic = 'identity.partner.v1' AND aggregate_id = ? ORDER BY sequence")
                .param(partner.toString()).query(String.class).list();
    }

    private List<String> payloads(UUID partner) {
        return jdbc.sql("SELECT payload::text FROM outbox_event WHERE aggregate_id = ?").param(partner.toString()).query(String.class).list();
    }

    private List<Long> versions(UUID partner) {
        return jdbc.sql("SELECT (payload::json->>'aggregateVersion')::bigint FROM outbox_event WHERE aggregate_id = ? ORDER BY sequence")
                .param(partner.toString()).query(Long.class).list();
    }

    private static RequestPostProcessor as(UUID user, String... roles) {
        return jwt().jwt(token -> token.subject(user.toString()).claim("given_name", "Amel").claim("family_name", "Test")
                        .claim("email", user + "@example.test").claim("email_verified", true))
                .authorities(java.util.Arrays.stream(roles).map(role -> new SimpleGrantedAuthority("ROLE_" + role)).toArray(SimpleGrantedAuthority[]::new));
    }
}
