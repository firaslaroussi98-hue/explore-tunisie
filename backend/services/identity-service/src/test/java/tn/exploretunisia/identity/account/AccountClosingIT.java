package tn.exploretunisia.identity.account;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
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
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import tn.exploretunisia.commons.security.ServiceToken;
import tn.exploretunisia.identity.account.application.AccountBlockSync;
import tn.exploretunisia.identity.account.application.AccountErasure;
import tn.exploretunisia.testsupport.TestInfrastructure;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedQueue;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** A traveler closes the account, a super administrator restores it, or it is erased a year later. Keycloak is real. */
@SpringBootTest(properties = {"etx.keycloak.sync-interval=PT1H", "etx.archive.erase-interval=PT1H"})
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Tag("integration")
class AccountClosingIT {

    private static final String CLOSURE = "/api/v1/me/closure";
    private static final String ARCHIVE = "/api/v1/admin/archive/accounts";
    private static final String NOTHING_BOOKED = "{\"upcomingBookings\": 0, \"waitingForPayment\": 0, \"refundsStarting\": 0}";
    private static final String NOTHING_PAID = "{\"openPayments\": 0, \"openRefunds\": 0}";

    /** What booking-service and payment-service answer; empty: they are down. */
    private static volatile String booking;
    private static volatile String payment;
    private static volatile String sales;
    private static volatile String owed;
    private static final ConcurrentLinkedQueue<String> ASKED = new ConcurrentLinkedQueue<>();
    private static final HttpServer SERVICES = services();

    @DynamicPropertySource
    static void infrastructure(DynamicPropertyRegistry registry) {
        TestInfrastructure.postgres(registry);
        TestInfrastructure.kafka(registry);
        registry.add("etx.keycloak.url", TestInfrastructure::keycloakUrl);
        registry.add("etx.obligations.token-url", () -> TestInfrastructure.keycloakUrl()
                + "/realms/explore-tunisia/protocol/openid-connect/token");
        registry.add("etx.obligations.booking-url", () -> "http://localhost:" + SERVICES.getAddress().getPort() + "/booking");
        registry.add("etx.obligations.payment-url", () -> "http://localhost:" + SERVICES.getAddress().getPort() + "/payment");
    }

    @Autowired
    private MockMvc http;
    @Autowired
    private JdbcClient jdbc;
    @Autowired
    private AccountBlockSync sync;
    @Autowired
    private AccountErasure erasure;

    private final String email = UUID.randomUUID() + "@example.test";
    private final RestClient keycloak = keycloak();
    private final RequestPostProcessor superAdmin = as(UUID.randomUUID(), "SUPER_ADMIN");
    private final RequestPostProcessor admin = as(UUID.randomUUID(), "ADMIN");

    @BeforeEach
    void nothingIsOpen() {
        booking = NOTHING_BOOKED;
        payment = NOTHING_PAID;
        sales = "{\"openBookings\": 0, \"earnedBookings\": 0}";
        owed = "{\"balance\": 0, \"settledBookings\": 0}";
        ASKED.clear();
    }

    @AfterAll
    static void stop() {
        SERVICES.stop(0);
    }

    @Test
    void theProfileShowsTheAddressOfTheLoginAndANewNameIsAlsoTheOneOfTheLogin() throws Exception {
        UUID id = register();
        RequestPostProcessor me = traveler(id, Instant.now());
        http.perform(get("/api/v1/me").with(me)).andExpect(status().isNotFound());
        http.perform(post("/api/v1/users/register").with(me).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.firstName").value("Amel"));
        change(me, "{\"firstName\": \"Leïla\", \"lastName\": \"Ben Ali\", \"language\": \"AR\"}").andExpect(status().isOk());
        http.perform(get("/api/v1/me").with(me)).andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.firstName").value("Leïla")).andExpect(jsonPath("$.language").value("AR"));
        assertThat(user(id)).containsEntry("firstName", "Leïla").containsEntry("lastName", "Ben Ali").containsEntry("enabled", true)
                .containsEntry("emailVerified", true);
        change(me, "{\"firstName\": \"<b>\"}").andExpect(status().isBadRequest());
    }

    @Test
    void closingNeedsAFreshLogin() throws Exception {
        UUID id = register();
        for (Instant login : new Instant[]{null, Instant.now().minusSeconds(301)}) {
            http.perform(get(CLOSURE).with(traveler(id, login))).andExpect(status().isOk())
                    .andExpect(jsonPath("$.freshLogin").value(false)).andExpect(jsonPath("$.obstacles").isEmpty());
            close(traveler(id, login)).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("LOGIN_AGAIN"));
        }
        assertThat(ASKED).as("looking never stops anybody from booking").noneMatch(question -> question.startsWith("POST"));
        assertThat(user(id).get("enabled")).isEqualTo(true);
        assertThat(jdbc.sql("SELECT count(*) FROM outbox_event WHERE aggregate_id = ?").param(id.toString()).query(Long.class).single()).isZero();
    }

    @Test
    void somethingOpenKeepsTheAccount() throws Exception {
        UUID id = register();
        RequestPostProcessor me = traveler(id, Instant.now());
        booking = "{\"upcomingBookings\": 1, \"waitingForPayment\": 1, \"refundsStarting\": 0}";
        payment = "{\"openPayments\": 0, \"openRefunds\": 1}";
        http.perform(get(CLOSURE).with(me)).andExpect(jsonPath("$.freshLogin").value(true)).andExpect(jsonPath("$.obstacles",
                org.hamcrest.Matchers.containsInAnyOrder("UPCOMING_BOOKING", "WAITING_FOR_PAYMENT", "OPEN_REFUND")));
        close(me).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("ACCOUNT_IN_USE"));

        booking = null;
        payment = NOTHING_PAID;
        close(me).andExpect(status().isServiceUnavailable()).andExpect(jsonPath("$.code").value("CHECK_UNAVAILABLE"));
        booking = NOTHING_BOOKED;
        payment = null;
        close(me).andExpect(status().isServiceUnavailable());
        payment = "{}";
        close(me).andExpect(status().isServiceUnavailable());
        assertThat(ASKED).as("bookings stop only once nothing else is in the way").noneMatch(question -> question.startsWith("POST"));
        sync.run();
        assertThat(user(id).get("enabled")).isEqualTo(true);
    }

    @Test
    void staffSuspendedProvidersAndWaitingApplicantsCannotCloseTheirAccount() throws Exception {
        UUID staff = byName("support1");
        close(as(staff, "SUPPORT", Instant.now(), "support1@example.tn")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ACCOUNT_IN_USE"));
        for (String state : List.of("DRAFT", "REJECTED", "SUBMITTED", "CHANGES_REQUESTED", "ACTIVE", "SUSPENDED")) {
            UUID id = register(UUID.randomUUID() + "@example.test");
            RequestPostProcessor me = traveler(id, Instant.now());
            http.perform(post("/api/v1/users/register").with(as(id, "TRAVELER", Instant.now(), id + "@example.test"))
                    .contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isCreated());
            applicant(id, state);
            boolean free = List.of("DRAFT", "REJECTED", "ACTIVE").contains(state);
            var answer = http.perform(get(CLOSURE).with(me)).andReturn().getResponse().getContentAsString();
            assertThat(answer).as(state).contains(free ? "\"obstacles\":[]"
                    : state.equals("SUSPENDED") ? "\"obstacles\":[\"PROVIDER\"]" : "\"obstacles\":[\"APPLICATION\"]");
        }
    }

    @Test
    void aClosedAccountIsArchivedAndComesBackAsItWas() throws Exception {
        UUID id = register();
        RequestPostProcessor me = traveler(id, Instant.now());
        close(me).andExpect(status().isOk()).andExpect(jsonPath("$.restorableUntil").isNotEmpty());
        assertThat(ASKED).filteredOn(question -> question.startsWith("POST")).singleElement().asString().contains(id.toString());
        close(me).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("ACCOUNT_CLOSED"));
        http.perform(get("/api/v1/me").with(me)).andExpect(status().isNotFound());
        change(me, "{\"firstName\": \"X\"}").andExpect(status().isNotFound());
        http.perform(post("/api/v1/users/register").with(me).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("ACCOUNT_CLOSED"));

        // Without waiting for the next round: until then "Sign in" would let the person in again without a password.
        assertThat(user(id)).containsEntry("enabled", false).containsEntry("firstName", "Amel");
        http.perform(get("/api/v1/admin/users/" + id).with(admin)).andExpect(jsonPath("$.closed").value(true))
                .andExpect(jsonPath("$.blocked").value(false));
        http.perform(post("/api/v1/admin/users/" + id + "/unblock").with(admin).contentType(MediaType.APPLICATION_JSON)
                .content("{\"reason\": \"x\"}")).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("ACCOUNT_CLOSED"));

        // Only the message about the closing still reaches the person.
        RequestPostProcessor notification = as(UUID.randomUUID(), "CONTACT_READER", null, null);
        http.perform(get("/internal/contacts/" + id).with(notification)).andExpect(status().isNotFound());
        http.perform(get("/internal/contacts/" + id + "?closed=true").with(notification)).andExpect(jsonPath("$.email").value(email));

        http.perform(get(ARCHIVE).with(admin)).andExpect(status().isForbidden());
        restore(id, "x", admin).andExpect(status().isForbidden());
        http.perform(get(ARCHIVE).with(superAdmin)).andExpect(status().isOk())
                .andExpect(jsonPath("$.items[?(@.id == '" + id + "')].email").value(email));
        find(email.toUpperCase()).andExpect(jsonPath("$.id").value(id.toString()));
        find("nobody@example.test").andExpect(status().isNotFound());
        restore(id, " ", superAdmin).andExpect(status().isBadRequest());
        restore(id, "Asked by phone", superAdmin).andExpect(status().isNoContent());
        restore(id, "Twice", superAdmin).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("ACCOUNT_NOT_CLOSED"));
        sync.run();
        assertThat(user(id).get("enabled")).isEqualTo(true);
        http.perform(get("/api/v1/me").with(me)).andExpect(jsonPath("$.firstName").value("Amel"));

        assertThat(jdbc.sql("SELECT event_type FROM outbox_event WHERE topic = 'identity.account.v1' AND aggregate_id = ? ORDER BY sequence")
                .param(id.toString()).query(String.class).list()).containsExactly("account.closed.v1", "account.restored.v1");
        assertThat(jdbc.sql("SELECT payload FROM outbox_event WHERE aggregate_id = ?").param(id.toString()).query(String.class).list())
                .allSatisfy(payload -> assertThat(payload).doesNotContain(email, "Amel"));
        assertThat(jdbc.sql("SELECT action || ' ' || coalesce(detail, '') FROM audit_log WHERE target_id = ? ORDER BY occurred_at")
                .param(id.toString()).query(String.class).list()).containsExactly("ACCOUNT_CLOSED ", "ACCOUNT_RESTORED Asked by phone");
    }

    @Test
    void aProviderLeavesOnceNothingIsBookedAndNothingIsOwed() throws Exception {
        UUID id = register();
        RequestPostProcessor me = traveler(id, Instant.now());
        http.perform(post("/api/v1/users/register").with(me).contentType(MediaType.APPLICATION_JSON).content("{}"));
        applicant(id, "ACTIVE");
        sales = "{\"openBookings\": 2, \"earnedBookings\": 0}";
        owed = "{\"balance\": 85000, \"settledBookings\": 0}";
        http.perform(get(CLOSURE).with(me)).andExpect(jsonPath("$.obstacles",
                org.hamcrest.Matchers.containsInAnyOrder("PROVIDER_BOOKINGS", "PROVIDER_BALANCE")));
        close(me).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("ACCOUNT_IN_USE"));
        sales = "{\"openBookings\": 0, \"earnedBookings\": 3}";
        owed = "{\"balance\": -5, \"settledBookings\": 3}";
        close(me).andExpect(status().isConflict());
        // Nothing is owed only because payment-service has not heard of the third outing yet.
        owed = "{\"balance\": 0, \"settledBookings\": 2}";
        close(me).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("ACCOUNT_IN_USE"));
        http.perform(get(CLOSURE).with(me)).andExpect(jsonPath("$.obstacles", org.hamcrest.Matchers.contains("PROVIDER_BALANCE")));
        for (String unclear : new String[]{null, "{}", "{\"balance\": 0}"}) {
            owed = unclear;
            close(me).andExpect(status().isServiceUnavailable());
        }
        assertThat(ASKED).as("sales stop only once nothing else is in the way").noneMatch(question -> question.startsWith("POST"));
        assertThat(providerOf(id)).isEqualTo("ACTIVE");

        owed = "{\"balance\": 0, \"settledBookings\": 3}";
        jdbc.sql("""
                INSERT INTO provider_application (id, provider_profile_id, purpose, status, offers_sea_activities, submitted_at, created_at, updated_at, version)
                SELECT gen_random_uuid(), p.id, 'STAYS', 'SUBMITTED', false, now(), now(), now(), 0
                  FROM provider_profile p JOIN user_profile u ON u.id = p.user_profile_id WHERE u.keycloak_user_id = ?""").param(id).update();
        close(me).andExpect(status().isOk());
        assertThat(staysRequestOf(id)).as("nobody checks the licence of somebody who left").isEqualTo("DRAFT");
        assertThat(ASKED).filteredOn(question -> question.startsWith("POST")).hasSize(2).first().asString().contains("/internal/providers/");
        assertThat(providerOf(id)).isEqualTo("CLOSED");
        restore(id, "Asked by phone", superAdmin).andExpect(status().isNoContent());
        assertThat(providerOf(id)).isEqualTo("ACTIVE");
        close(me).andExpect(status().isOk());

        jdbc.sql("UPDATE user_profile SET valid_from = now() - interval '2 years', valid_to = now() - interval '1 year 1 hour' WHERE keycloak_user_id = ?").param(id).update();
        for (String due : new String[]{"{\"balance\": 85000, \"settledBookings\": 3}", null}) {
            owed = due;
            erasure.run();
            assertThat(jdbc.sql("SELECT erased_at IS NULL FROM user_profile WHERE keycloak_user_id = ?").param(id).query(Boolean.class).single())
                    .as("a transfer came back, or nobody knows").isTrue();
        }
        owed = "{\"balance\": 0, \"settledBookings\": 3}";
        erasure.run();
        assertThat(jdbc.sql("""
                SELECT concat_ws('|', p.status, p.business_name, p.contact_email, p.phone, p.address, p.registration_number, p.description)
                  FROM user_profile u JOIN provider_profile p ON p.user_profile_id = u.id WHERE u.keycloak_user_id = ?""").param(id)
                .query(String.class).single()).isEqualTo("CLOSED|-");
        assertThat(jdbc.sql("""
                SELECT o.event_type FROM outbox_event o JOIN provider_profile p ON p.id::text = o.aggregate_id JOIN user_profile u ON u.id = p.user_profile_id
                 WHERE u.keycloak_user_id = ? ORDER BY o.sequence""").param(id).query(String.class).list())
                .containsExactly("provider.closed.v1", "provider.reopened.v1", "provider.closed.v1", "provider.erased.v1");
    }

    @Test
    void aPartnerLeavesOnceItsBookingsAreOverAndItIsPaid() throws Exception {
        UUID id = register();
        RequestPostProcessor me = traveler(id, Instant.now());
        http.perform(post("/api/v1/users/register").with(me).contentType(MediaType.APPLICATION_JSON).content("{}"));
        UUID partner = partner(id, "SUBMITTED");
        http.perform(get(CLOSURE).with(me)).andExpect(jsonPath("$.obstacles", org.hamcrest.Matchers.contains("APPLICATION")));
        jdbc.sql("UPDATE partner_profile SET status = 'SUSPENDED', code = 'abcdefgh' WHERE id = ?").param(partner).update();
        http.perform(get(CLOSURE).with(me)).andExpect(jsonPath("$.obstacles", org.hamcrest.Matchers.contains("PARTNER")));
        jdbc.sql("UPDATE partner_profile SET status = 'ACTIVE' WHERE id = ?").param(partner).update();

        sales = "{\"openBookings\": 1, \"earnedBookings\": 1}";
        owed = "{\"balance\": 0, \"settledBookings\": 0}";
        http.perform(get(CLOSURE).with(me)).andExpect(jsonPath("$.obstacles",
                org.hamcrest.Matchers.containsInAnyOrder("PARTNER_BOOKINGS", "PARTNER_BALANCE")));
        close(me).andExpect(status().isConflict());
        sales = null;
        close(me).andExpect(status().isServiceUnavailable());
        assertThat(ASKED).noneMatch(question -> question.startsWith("POST"));

        sales = "{\"openBookings\": 0, \"earnedBookings\": 1}";
        owed = "{\"balance\": 0, \"settledBookings\": 1}";
        close(me).andExpect(status().isOk());
        assertThat(ASKED).filteredOn(question -> question.startsWith("POST")).first().asString()
                .isEqualTo("POST /booking/internal/partners/" + partner + "/closing");
        assertThat(partnerOf(id)).isEqualTo("CLOSED");
        restore(id, "Asked by phone", superAdmin).andExpect(status().isNoContent());
        assertThat(partnerOf(id)).isEqualTo("ACTIVE");
        close(me).andExpect(status().isOk());

        jdbc.sql("UPDATE outbox_event SET published_at = now() WHERE aggregate_id = ?").param(partner.toString()).update();
        jdbc.sql("UPDATE user_profile SET valid_from = now() - interval '2 years', valid_to = now() - interval '1 year 1 hour' WHERE keycloak_user_id = ?").param(id).update();
        owed = "{\"balance\": 6000, \"settledBookings\": 1}";
        erasure.run();
        assertThat(jdbc.sql("SELECT name FROM partner_profile WHERE id = ?").param(partner).query(String.class).single()).isEqualTo("Dar Amel");
        owed = "{\"balance\": 0, \"settledBookings\": 1}";
        erasure.run();
        assertThat(jdbc.sql("SELECT concat_ws('|', status, name, contact_email, phone, address, registration_number, reason) FROM partner_profile WHERE id = ?")
                .param(partner).query(String.class).single()).isEqualTo("CLOSED|-");
        assertThat(jdbc.sql("SELECT event_type FROM outbox_event WHERE topic = 'identity.partner.v1' AND aggregate_id = ? ORDER BY sequence")
                .param(partner.toString()).query(String.class).list())
                .containsExactly("partner.closed.v1", "partner.reopened.v1", "partner.closed.v1", "partner.erased.v1");
        assertThat(jdbc.sql("SELECT payload::text FROM outbox_event WHERE aggregate_id = ?").param(partner.toString()).query(String.class).list())
                .noneMatch(payload -> payload.contains("Dar Amel"));
    }

    @Test
    void aBlockedAccountStaysBlockedWhenItIsRestored() throws Exception {
        UUID id = register();
        close(traveler(id, Instant.now())).andExpect(status().isOk());
        jdbc.sql("UPDATE account_block SET blocked = true, pending = true WHERE user_id = ?").param(id).update();
        restore(id, "Mistake", superAdmin).andExpect(status().isNoContent());
        sync.run();
        assertThat(user(id).get("enabled")).isEqualTo(false);
    }

    @Test
    void afterAYearThePersonIsErasedForGoodAndTheNumberStays() throws Exception {
        UUID id = register();
        RequestPostProcessor me = traveler(id, Instant.now());
        http.perform(post("/api/v1/users/register").with(me).contentType(MediaType.APPLICATION_JSON).content("{}"));
        applicant(id, "REJECTED");
        jdbc.sql("""
                INSERT INTO outbox_event (id, aggregate_type, aggregate_id, event_type, topic, payload, occurred_at, published_at)
                SELECT gen_random_uuid(), 'Provider', p.id::text, 'provider.application.rejected.v1', 'identity.provider.v1', 'Amel Tours', now(), now()
                  FROM provider_profile p JOIN user_profile u ON u.id = p.user_profile_id WHERE u.keycloak_user_id = ?""").param(id).update();
        close(me).andExpect(status().isOk());
        sync.run();
        erasure.run();
        assertThat(user(id)).as("the year is not over").isNotNull();

        jdbc.sql("UPDATE user_profile SET valid_from = now() - interval '2 years', valid_to = now() - interval '1 year 1 hour' WHERE keycloak_user_id = ?").param(id).update();
        erasure.run();
        erasure.run();
        assertThatThrownBy(() -> user(id)).isInstanceOf(HttpClientErrorException.NotFound.class);
        assertThat(jdbc.sql("""
                SELECT concat_ws('|', u.email, u.first_name, u.last_name, p.contact_email, p.phone, p.address, p.registration_number,
                                 p.description, p.business_name, a.decision_reason)
                  FROM user_profile u JOIN provider_profile p ON p.user_profile_id = u.id
                  JOIN provider_application a ON a.provider_profile_id = p.id WHERE u.keycloak_user_id = ?""").param(id)
                .query(String.class).single()).isEqualTo("-|-");
        assertThat(jdbc.sql("SELECT DISTINCT table_name FROM record_history WHERE row_id = ?").param(id.toString()).query(String.class).list())
                .as("the archive opens the history with the number of the account").contains("user_profile");
        assertThat(jdbc.sql("SELECT count(*) FROM record_history WHERE data::text LIKE '%' || ? || '%' OR data::text LIKE '%Amel%'")
                .param(email).query(Long.class).single()).as("the history never knew the details").isZero();
        assertThat(jdbc.sql("SELECT event_type FROM outbox_event WHERE topic = 'identity.account.v1' AND aggregate_id = ? ORDER BY sequence")
                .param(id.toString()).query(String.class).list()).containsExactly("account.closed.v1", "account.erased.v1");
        assertThat(jdbc.sql("SELECT payload::text FROM outbox_event WHERE topic = 'identity.provider.v1' ORDER BY sequence DESC LIMIT 2")
                .query(String.class).list()).as("the copies of the name are emptied, and what was sent is forgotten")
                .satisfiesExactly(last -> assertThat(last).contains("provider.erased.v1").contains("\"businessName\":\"-\""),
                        sent -> assertThat(sent).isEqualTo("{}"));
        http.perform(get(ARCHIVE).with(superAdmin)).andExpect(jsonPath("$.items[?(@.id == '" + id + "')].erasedAt").isNotEmpty());
        restore(id, "Too late", superAdmin).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("ACCOUNT_ERASED"));
        assertThat(register()).as("the address is free again").isNotEqualTo(id);
    }

    /** The profile follows the new address in a transaction of its own, which must not wait for the one that saves the application. */
    @Test
    @Timeout(30)
    void somebodyWithANewAddressCanApplyAsAProvider() throws Exception {
        UUID id = register();
        http.perform(post("/api/v1/users/register").with(traveler(id, Instant.now())).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isCreated());
        http.perform(put("/api/v1/me/provider-application").with(as(id, "TRAVELER", Instant.now(), "new-" + email))
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"businessName": "Voiles", "contactEmail": "c@example.test", "phone": "+21600000000", "address": "Port",
                                 "registrationNumber": "1", "description": "", "offersSeaActivities": false}"""))
                .andExpect(status().isOk());
        assertThat(jdbc.sql("SELECT email FROM user_profile WHERE keycloak_user_id = ?").param(id).query(String.class).single())
                .isEqualTo("new-" + email);
    }

    private UUID partner(UUID user, String state) {
        UUID partner = UUID.randomUUID();
        jdbc.sql("""
                INSERT INTO partner_profile (id, user_profile_id, name, contact_email, phone, address, registration_number, status, reason,
                                             submitted_at, created_at, updated_at, version)
                SELECT ?, id, 'Dar Amel', 'amel@example.test', '20', 'Rue', 'R1', ?, 'Words', now(), now(), now(), 0
                  FROM user_profile WHERE keycloak_user_id = ?""").params(partner, state, user).update();
        return partner;
    }

    private String partnerOf(UUID user) {
        return jdbc.sql("SELECT p.status FROM partner_profile p JOIN user_profile u ON u.id = p.user_profile_id WHERE u.keycloak_user_id = ?")
                .param(user).query(String.class).single();
    }

    private String providerOf(UUID user) {
        return jdbc.sql("SELECT p.status FROM provider_profile p JOIN user_profile u ON u.id = p.user_profile_id WHERE u.keycloak_user_id = ?")
                .param(user).query(String.class).single();
    }

    private String staysRequestOf(UUID user) {
        return jdbc.sql("""
                SELECT a.status FROM provider_application a JOIN provider_profile p ON p.id = a.provider_profile_id JOIN user_profile u ON u.id = p.user_profile_id
                 WHERE u.keycloak_user_id = ? AND a.purpose = 'STAYS'""").param(user).query(String.class).single();
    }

    private void applicant(UUID user, String state) {
        UUID provider = UUID.randomUUID();
        boolean decided = state.equals("ACTIVE") || state.equals("SUSPENDED");
        jdbc.sql("""
                INSERT INTO provider_profile (id, user_profile_id, business_name, contact_email, phone, address, registration_number,
                                              description, status, approved_at, created_at, updated_at, version)
                SELECT ?, id, 'Amel Tours', 'amel@example.test', '20', 'Rue', 'R1', 'Words', ?, CASE WHEN ? THEN now() END, now(), now(), 0
                  FROM user_profile WHERE keycloak_user_id = ?""").params(provider, decided ? state : "APPLICANT", decided, user).update();
        jdbc.sql("""
                INSERT INTO provider_application (id, provider_profile_id, purpose, status, offers_sea_activities, decided_at, decision_reason,
                                                  created_at, updated_at, version)
                VALUES (?, ?, 'BUSINESS', ?, false, now(), 'Amel sent no paper', now(), now(), 0)""")
                .params(UUID.randomUUID(), provider, decided ? "APPROVED" : state).update();
    }

    private ResultActions close(RequestPostProcessor who) throws Exception {
        return http.perform(post(CLOSURE).with(who).contentType(MediaType.APPLICATION_JSON).content("{\"language\": \"fr\"}"));
    }

    private ResultActions change(RequestPostProcessor who, String body) throws Exception {
        return http.perform(patch("/api/v1/me").with(who).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private ResultActions restore(UUID id, String reason, RequestPostProcessor who) throws Exception {
        return http.perform(post(ARCHIVE + "/" + id + "/restore").with(who).contentType(MediaType.APPLICATION_JSON)
                .content("{\"reason\": \"" + reason + "\"}"));
    }

    private ResultActions find(String address) throws Exception {
        return http.perform(post(ARCHIVE + "/find").with(superAdmin).contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\": \"" + address + "\"}"));
    }

    private UUID register() {
        return register(email);
    }

    private UUID register(String address) {
        String location = keycloak.post().contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("username", address, "email", address, "emailVerified", true, "enabled", true, "firstName", "Amel",
                        "lastName", "Test")).retrieve().toBodilessEntity().getHeaders().getLocation().getPath();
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

    private static RestClient keycloak() {
        return RestClient.builder().baseUrl(TestInfrastructure.keycloakUrl() + "/admin/realms/explore-tunisia/users")
                .defaultHeaders(headers -> headers.setBearerAuth(new ServiceToken(TestInfrastructure.keycloakUrl()
                        + "/realms/explore-tunisia/protocol/openid-connect/token", "etx-identity", "dev-only-identity-secret").value()))
                .build();
    }

    private RequestPostProcessor traveler(UUID user, Instant login) {
        return as(user, "TRAVELER", login, email);
    }

    private static RequestPostProcessor as(UUID user, String role) {
        return as(user, role, null, null);
    }

    private static RequestPostProcessor as(UUID user, String role, Instant login, String email) {
        return jwt().jwt(token -> {
            token.subject(user.toString()).claim("given_name", "Amel").claim("family_name", "Test");
            if (login != null) {
                token.claim("auth_time", login.getEpochSecond());
            }
            if (email != null) {
                token.claim("email", email).claim("email_verified", true);
            }
        }).authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }

    private static HttpServer services() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
            server.createContext("/", exchange -> {
                String path = exchange.getRequestURI().getPath();
                ASKED.add(exchange.getRequestMethod() + " " + path);
                boolean aboutProvider = path.contains("/internal/providers/") || path.contains("/internal/partners/");
                String answer = path.startsWith("/booking/") ? aboutProvider ? sales : booking : aboutProvider ? owed : payment;
                boolean allowed = exchange.getRequestHeaders().getFirst("Authorization").startsWith("Bearer ey");
                byte[] body = (answer == null ? "" : answer).getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().set("Content-Type", "application/json");
                exchange.sendResponseHeaders(!allowed ? 401 : answer == null ? 503 : 200, body.length == 0 ? -1 : body.length);
                exchange.getResponseBody().write(body);
                exchange.close();
            });
            server.start();
            return server;
        } catch (IOException ex) {
            throw new IllegalStateException(ex);
        }
    }
}
