package tn.exploretunisia.payment.earnings;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.http.MediaType;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import tn.exploretunisia.payment.PaymentIntegrationTest;
import tn.exploretunisia.payment.earnings.domain.Referral;
import tn.exploretunisia.payment.earnings.domain.Sale;
import tn.exploretunisia.payment.payment.application.port.out.PaymentProvider.State;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** The share of a hotel: when it is earned, what the hotel may see, and how finance pays it. */
class PartnerEarningsIT extends PaymentIntegrationTest {

    private static final String RIB = "10006035183598478831";
    private static final String MINE = "/api/v1/partner/earnings";
    private static final String BANK = "/api/v1/partner/payout-account";

    @Autowired
    private MockMvc http;
    @Autowired
    private KafkaTemplate<String, String> kafka;

    private final UUID provider = UUID.randomUUID();
    private final UUID partner = UUID.randomUUID();
    private final UUID activity = UUID.randomUUID();
    /** Already the first of June in Tunisia. */
    private final Sale sale = new Sale(provider, UUID.randomUUID(), Instant.parse("2027-05-31T23:30:00Z"), new Referral(partner, activity, "Kayak"));
    private final String account = "/api/v1/admin/partner-earnings/" + partner;
    private final RequestPostProcessor finance = user("FINANCE", null);
    private final RequestPostProcessor hotel = user("PARTNER", partner);

    @Test
    void theShareComesOutOfOurCommissionAndCountsOnce() {
        earned();
        payments.bookingFinished(booking, sale);
        assertThat(lines()).containsExactly("SHARE 5000");
        assertThat(jdbc.sql("SELECT type || ' ' || amount FROM ledger_entry WHERE provider_id = ? ORDER BY sequence").param(provider)
                .query(String.class).list()).as("nothing changes for the provider").containsExactly("GROSS 100000", "COMMISSION -15000");
    }

    @Test
    void aCancelledBookingEarnsNothingEvenWhenAPartIsKept() {
        paid();
        payments.paidBookingCancelled(booking, 50_000, sale);
        payments.paidBookingCancelled(booking, 50_000, sale);
        assertThat(lines()).isEmpty();
    }

    @Test
    void withoutAHotelNothingIsWrittenAnywhere() {
        paid();
        payments.bookingFinished(booking, new Sale(provider, UUID.randomUUID(), Instant.now()));
        assertThat(jdbc.sql("SELECT count(*) FROM partner_entry WHERE booking_id = ?").param(booking).query(Long.class).single()).isZero();
    }

    @Test
    void theShareIsTheOneOfTheDayOfTheBookingAndAFractionStaysWithTheSite() {
        jdbc.sql("UPDATE payment SET amount = 45599, partner_percent = 3 WHERE id = ?").param(payment).update();
        earned();
        assertThat(lines()).containsExactly("SHARE 1367");
    }

    @Test
    void aHotelNeverGetsMoreThanOurCommission() {
        assertThatThrownBy(() -> jdbc.sql("UPDATE payment SET partner_percent = 16 WHERE id = ?").param(payment).update())
                .isInstanceOf(DataAccessException.class).hasMessageContaining("ck_payment_partner_percent");
    }

    /** identity-service compares how many bookings both services know: one that is missing would keep the account open for ever. */
    @Test
    void aShareOfNothingIsStillWrittenDown() throws Exception {
        jdbc.sql("UPDATE payment SET amount = 19 WHERE id = ?").param(payment).update();
        earned();
        assertThat(lines()).containsExactly("SHARE 0");
        String path = "/internal/partners/" + partner + "/obligations";
        for (String role : new String[]{"TRAVELER", "PROVIDER", "PARTNER", "FINANCE", "ADMIN"}) {
            http.perform(get(path).with(user(role, partner))).andExpect(status().isForbidden());
        }
        http.perform(get(path).with(user("ACCOUNT_CHECKER", null))).andExpect(status().isOk())
                .andExpect(content().json("{\"balance\": 0, \"settledBookings\": 1}"));
    }

    @Test
    void theHotelSeesTheActivityTheMonthAndItsShareAndNothingAboutTheTraveler() throws Exception {
        earned();
        http.perform(get(MINE).with(hotel)).andExpect(status().isOk()).andExpect(jsonPath("$.balance").value(5_000)).andExpect(jsonPath("$.currency").value("TND"));
        http.perform(get(MINE + "/entries").with(hotel)).andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.items[0].type").value("SHARE")).andExpect(jsonPath("$.items[0].amount").value(5_000))
                .andExpect(jsonPath("$.items[0].activityTitle").value("Kayak")).andExpect(jsonPath("$.items[0].month").value("2027-06"))
                .andExpect(jsonPath("$.items[0].occurredAt").doesNotExist()).andExpect(jsonPath("$.items[0].bookingId").doesNotExist())
                .andExpect(content().string(not(containsString(customer.toString())))).andExpect(content().string(not(containsString("2027-05-31"))));
        http.perform(get(MINE + "/months?from=2027-05&to=2027-06").with(hotel)).andExpect(content().json("""
                {"currency": "TND", "months": [{"month": "2027-06", "activityId": "%s", "activityTitle": "Kayak", "earned": 5000}]}""".formatted(activity)));
        http.perform(get(MINE + "/months?from=2027-01&to=2027-05").with(hotel)).andExpect(jsonPath("$.months").isEmpty());
        http.perform(get(MINE + "/months?from=2025-01&to=2027-05").with(hotel)).andExpect(status().isBadRequest());

        RequestPostProcessor other = user("PARTNER", UUID.randomUUID());
        http.perform(get(MINE).with(other)).andExpect(jsonPath("$.balance").value(0));
        http.perform(get(MINE + "/entries").with(other)).andExpect(jsonPath("$.items").isEmpty());
        http.perform(get(MINE + "/months?from=2027-05&to=2027-06").with(other)).andExpect(jsonPath("$.months").isEmpty());
        http.perform(get(MINE).with(user("PARTNER", null))).andExpect(status().isForbidden());
        for (String role : new String[]{"TRAVELER", "PROVIDER", "FINANCE", "ADMIN"}) {
            http.perform(get(MINE).with(user(role, partner))).andExpect(status().isForbidden());
        }
        http.perform(get(account + "/entries").with(finance)).andExpect(jsonPath("$.items[0].bookingId").value(booking.toString()))
                .andExpect(jsonPath("$.items[0].occurredAt").exists());
    }

    @Test
    void financeWritesDownATransferAndCanTakeItBack() throws Exception {
        earned();
        payOut(5_001, "1", "k1").andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("PAYOUT_ABOVE_BALANCE"));
        payOut(0, "1", "k1").andExpect(status().isBadRequest());
        payOut(4_000, "1", "k1").andExpect(status().isNoContent());
        payOut(4_000, "1", "k1").andExpect(status().isNoContent());
        payOut(4_000, "2", "k1").andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("IDEMPOTENCY_KEY_REUSED"));
        assertThat(lines()).containsExactly("SHARE 5000", "PAYOUT -4000");
        http.perform(get(MINE + "/entries").with(hotel)).andExpect(jsonPath("$.items[0].note").value("Transfer 1"))
                .andExpect(jsonPath("$.items[0].occurredAt").exists());

        UUID payout = jdbc.sql("SELECT id FROM partner_entry WHERE partner_id = ? AND type = 'PAYOUT'").param(partner).query(UUID.class).single();
        String reversal = "/api/v1/admin/partner-earnings/payouts/" + payout + "/reversal";
        json(reversal, "{\"note\": \"Came back\"}", finance).andExpect(status().isNoContent());
        json(reversal, "{\"note\": \"Came back\"}", finance).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("PAYOUT_ALREADY_REVERSED"));
        json("/api/v1/admin/earnings/payouts/" + payout + "/reversal", "{\"note\": \"x\"}", finance).andExpect(status().isNotFound());
        http.perform(get(account).with(finance)).andExpect(jsonPath("$.balance").value(5_000));
        http.perform(get(account + "/entries").with(finance)).andExpect(jsonPath("$.items[1].reversed").value(true));
        assertThat(jdbc.sql("SELECT action || ' ' || target_type || ' ' || detail FROM audit_log WHERE target_id = ? ORDER BY occurred_at").param(partner.toString())
                .query(String.class).list()).containsExactly("PAYOUT_RECORDED Partner 4000 TND: Transfer 1", "PAYOUT_REVERSED Partner 4000 TND: Came back");
        http.perform(get("/api/v1/admin/partner-earnings?size=100").with(finance)).andExpect(content().string(containsString(partner.toString())));
        http.perform(get("/api/v1/admin/partner-earnings/" + UUID.randomUUID()).with(finance)).andExpect(status().isNotFound());
        http.perform(get("/api/v1/admin/earnings/" + partner).with(finance)).andExpect(status().isNotFound());
    }

    @Test
    void onlyFinancePaysAndNeverThemselves() throws Exception {
        earned();
        for (String role : new String[]{"TRAVELER", "PROVIDER", "PARTNER", "MODERATOR", "SUPPORT"}) {
            RequestPostProcessor other = user(role, partner);
            http.perform(get("/api/v1/admin/partner-earnings").with(other)).andExpect(status().isForbidden());
            http.perform(get(account + "/entries").with(other)).andExpect(status().isForbidden());
            payOut(5, "1", "x", other).andExpect(status().isForbidden());
        }
        RequestPostProcessor both = user("FINANCE", partner);
        payOut(5, "1", "own", both).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("OWN_EARNINGS"));
        payOut(5, "1", "k").andExpect(status().isNoContent());
        UUID payout = jdbc.sql("SELECT id FROM partner_entry WHERE partner_id = ? AND type = 'PAYOUT'").param(partner).query(UUID.class).single();
        json("/api/v1/admin/partner-earnings/payouts/" + payout + "/reversal", "{\"note\": \"x\"}", both).andExpect(jsonPath("$.code").value("OWN_EARNINGS"));
    }

    @Test
    void twoTransfersAtTheSameMomentNeverPayMoreThanIsOwed() throws Exception {
        earned();
        try (var pool = Executors.newFixedThreadPool(8)) {
            List<Callable<Integer>> clicks = IntStream.range(0, 8).<Callable<Integer>>mapToObj(i ->
                    () -> payOut(3_000, "1", "together-" + i).andReturn().getResponse().getStatus()).toList();
            int accepted = 0;
            for (var answer : pool.invokeAll(clicks)) {
                accepted += answer.get() == 204 ? 1 : 0;
            }
            assertThat(accepted).isOne();
        }
        assertThat(lines()).containsExactly("SHARE 5000", "PAYOUT -3000");
    }

    @Test
    void theBankDetailsAreAsWellProtectedAsThoseOfAProvider() throws Exception {
        String opening = account + "/payout-account/opening";
        http.perform(put(BANK).with(user("PARTNER", partner, Instant.now().minusSeconds(301))).contentType(MediaType.APPLICATION_JSON).content(bank()))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("LOGIN_AGAIN"));
        http.perform(post(opening).with(finance)).andExpect(status().isNotFound());
        UUID person = UUID.randomUUID();
        http.perform(put(BANK).with(user("PARTNER", partner, Instant.now(), person)).contentType(MediaType.APPLICATION_JSON).content(bank())).andExpect(status().isOk())
                .andExpect(jsonPath("$.lastDigits").value("8831"));
        http.perform(get(BANK).with(user("PARTNER", UUID.randomUUID()))).andExpect(jsonPath("$.lastDigits").doesNotExist());
        for (String role : new String[]{"TRAVELER", "PROVIDER", "FINANCE", "ADMIN"}) {
            http.perform(get(BANK).with(user(role, partner))).andExpect(status().isForbidden());
        }
        assertThat(jdbc.sql("SELECT payload FROM outbox_event WHERE topic = 'payment.partner.v1' AND aggregate_id = ?").param(partner.toString())
                .query(String.class).list()).singleElement().asString().contains("partner.payout-account-changed.v1", person.toString()).doesNotContain("8831", "Dar");

        for (String role : new String[]{"PARTNER", "MODERATOR", "SUPPORT", "ADMIN", "SUPER_ADMIN"}) {
            http.perform(post(opening).with(user(role, null))).andExpect(status().isForbidden());
        }
        http.perform(post(opening).with(user("FINANCE", partner))).andExpect(jsonPath("$.code").value("OWN_EARNINGS"));
        http.perform(post("/api/v1/admin/earnings/" + partner + "/payout-account/opening").with(finance)).andExpect(status().isNotFound());
        http.perform(post(opening).with(finance)).andExpect(status().isOk()).andExpect(jsonPath("$.iban").value("TN59" + RIB))
                .andExpect(jsonPath("$.version").value(1));
        assertThat(jdbc.sql("SELECT target_type FROM audit_log WHERE target_id = ? AND action = 'PAYOUT_ACCOUNT_OPENED'").param(partner.toString())
                .query(String.class).list()).containsExactly("Partner");

        earned();
        payOut(1_000, "1", "a", finance, "1").andExpect(status().isNoContent());
        http.perform(put(BANK).with(user("PARTNER", partner, Instant.now())).contentType(MediaType.APPLICATION_JSON).content(bank())).andExpect(status().isOk());
        payOut(1_000, "1", "b", finance, "1").andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("PAYOUT_ACCOUNT_CHANGED"));
        http.perform(get(MINE + "/entries").with(hotel)).andExpect(jsonPath("$.items[0].accountDigits").value("8831"));
        assertThat(jdbc.sql("SELECT data::text FROM record_history WHERE row_id = ?").param(partner.toString()).query(String.class).list())
                .singleElement().asString().doesNotContain("8831", "sealed");
    }

    @Test
    void theBookCannotBeChanged() {
        earned();
        for (String change : List.of("UPDATE partner_entry SET amount = 1", "DELETE FROM partner_entry", "TRUNCATE partner_entry")) {
            assertThatThrownBy(() -> jdbc.sql(change).update()).as(change).isInstanceOf(DataAccessException.class).hasMessageContaining("append-only");
        }
    }

    @Test
    void theWholeWayThroughKafkaAndTheNameIsErasedWithTheAccount() throws Exception {
        paid();
        name("accepted", 4, "Dar Jasmin");
        name("updated", 3, "Old name");
        kafka.send("booking.booking.v1", booking.toString(), """
                {"eventId":"%s","eventType":"booking.no-show.v1","schemaVersion":1,"aggregateVersion":3,
                 "payload":{"bookingId":"%s","providerId":"%s","scheduleId":"%s","activityId":"%s","activityTitle":"Kayak","partnerId":"%s","startAt":"2027-05-10T08:00:00Z"}}"""
                .formatted(UUID.randomUUID(), booking, provider, UUID.randomUUID(), activity, partner));
        await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> http.perform(get(account).with(finance))
                .andExpect(jsonPath("$.name").value("Dar Jasmin")).andExpect(jsonPath("$.balance").value(5_000)));
        http.perform(put(BANK).with(user("PARTNER", partner, Instant.now())).contentType(MediaType.APPLICATION_JSON).content(bank())).andExpect(status().isOk());
        name("erased", 9, "-");
        await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> http.perform(get(account).with(finance)).andExpect(jsonPath("$.name").value("-")));
        assertThat(jdbc.sql("SELECT count(*) FROM partner_payout_account WHERE partner_id = ?").param(partner).query(Long.class).single()).isZero();
        assertThat(lines()).as("the books stay").containsExactly("SHARE 5000");
    }

    private void name(String type, int version, String name) {
        kafka.send("identity.partner.v1", partner.toString(), """
                {"eventId":"%s","eventType":"partner.%s.v1","schemaVersion":1,"aggregateVersion":%d,
                 "payload":{"partnerId":"%s","userId":"%s","name":"%s","code":"abcdefgh","status":"ACTIVE"}}"""
                .formatted(UUID.randomUUID(), type, version, partner, UUID.randomUUID(), name));
    }

    private void paid() {
        companySays(start(), State.SUCCEEDED);
    }

    private void earned() {
        paid();
        payments.bookingFinished(booking, sale);
    }

    private List<String> lines() {
        return jdbc.sql("SELECT type || ' ' || amount FROM partner_entry WHERE partner_id = ? ORDER BY sequence").param(partner).query(String.class).list();
    }

    private static String bank() {
        return "{\"holder\": \"Dar Jasmin\", \"number\": \"" + RIB + "\"}";
    }

    private ResultActions payOut(long amount, String transfer, String key) throws Exception {
        return payOut(amount, transfer, key, finance);
    }

    private ResultActions payOut(long amount, String transfer, String key, RequestPostProcessor who) throws Exception {
        return payOut(amount, transfer, key, who, "null");
    }

    private ResultActions payOut(long amount, String transfer, String key, RequestPostProcessor who, String version) throws Exception {
        return http.perform(post(account + "/payouts").with(who).header("Idempotency-Key", key).contentType(MediaType.APPLICATION_JSON)
                .content("{\"amount\": " + amount + ", \"note\": \"Transfer " + transfer + "\", \"accountVersion\": " + version + "}"));
    }

    private ResultActions json(String path, String body, RequestPostProcessor who) throws Exception {
        return http.perform(post(path).with(who).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private static RequestPostProcessor user(String role, UUID partner) {
        return user(role, partner, null);
    }

    private static RequestPostProcessor user(String role, UUID partner, Instant login) {
        return user(role, partner, login, UUID.randomUUID());
    }

    private static RequestPostProcessor user(String role, UUID partner, Instant login, UUID person) {
        return jwt().jwt(token -> {
            token.subject(person.toString());
            if (partner != null) {
                token.claim("partner_id", partner.toString());
            }
            if (login != null) {
                token.claim("auth_time", login);
            }
        }).authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }
}
