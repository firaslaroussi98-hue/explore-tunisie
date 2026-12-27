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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** What goes back to the traveler, what the site keeps and what the provider is owed. */
class EarningsIT extends PaymentIntegrationTest {

    @Autowired
    private MockMvc http;
    @Autowired
    private KafkaTemplate<String, String> kafka;

    private final UUID provider = UUID.randomUUID();
    private final Sale sale = new Sale(provider, UUID.randomUUID(), Instant.parse("2027-05-10T08:00:00Z"));
    private final RequestPostProcessor finance = user(UUID.randomUUID(), "FINANCE");

    @Test
    void aBookingThatTookPlaceIsSharedOnce() {
        paid();
        payments.bookingFinished(booking, sale);
        payments.bookingFinished(booking, sale);
        assertThat(lines()).containsExactly("GROSS 100000", "COMMISSION -15000");
        assertThat(refundStatuses()).isEmpty();
    }

    @Test
    void halfGoesBackAndTheRestIsShared() {
        paid();
        payments.paidBookingCancelled(booking, 50_000, sale);
        payments.paidBookingCancelled(booking, 50_000, sale);
        assertThat(lines()).containsExactly("GROSS 100000", "REFUND -50000", "COMMISSION -7500");
        refunds.sendRequested();
        refunds.sendRequested();
        assertThat(company.amounts).containsExactly(50_000L);
        assertThat(refundStatuses()).containsExactly("BOOKING_CANCELLED COMPLETED");
    }

    @Test
    void afterAFullRefundNobodyEarnedAnything() {
        paid();
        payments.paidBookingCancelled(booking, PRICE, sale);
        assertThat(lines()).isEmpty();
        assertThat(refundStatuses()).containsExactly("BOOKING_CANCELLED REQUESTED");
    }

    @Test
    void withoutARefundAllOfItIsSharedAndNothingIsSent() {
        paid();
        payments.paidBookingCancelled(booking, 0, sale);
        payments.paidBookingCancelled(booking, 0, sale);
        assertThat(lines()).containsExactly("GROSS 100000", "COMMISSION -15000");
        assertThat(refundStatuses()).isEmpty();
    }

    @Test
    void aFractionStaysWithTheProviderAndTheShareIsTheOneOfTheDayOfTheBooking() {
        jdbc.sql("UPDATE payment SET amount = 45501, commission_percent = 10 WHERE id = ?").param(payment).update();
        paid();
        payments.bookingFinished(booking, sale);
        assertThat(lines()).containsExactly("GROSS 45501", "COMMISSION -4550");
    }

    @Test
    void impossibleEventsFailInsteadOfMovingMoney() {
        assertThatThrownBy(() -> payments.bookingFinished(booking, sale)).as("not paid").isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> payments.paidBookingCancelled(booking, 0, sale)).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> payments.bookingFinished(UUID.randomUUID(), sale)).isInstanceOf(IllegalStateException.class);
        paid();
        for (long refund : new long[]{-1, PRICE + 1}) {
            assertThatThrownBy(() -> payments.paidBookingCancelled(booking, refund, sale)).isInstanceOf(IllegalArgumentException.class);
        }
        assertThat(lines()).isEmpty();
        assertThat(refundStatuses()).isEmpty();
    }

    @Test
    void aCompanyThatReturnsOnlyEverythingIsNeverAskedForAPart() throws Exception {
        company.inPart = false;
        jdbc.sql("UPDATE refund SET status = 'COMPLETED' WHERE status <> 'COMPLETED'").update();
        paid();
        payments.paidBookingCancelled(booking, 50_000, sale);
        refunds.sendRequested();
        minutesPass(60);
        refunds.sendRequested();
        assertThat(company.refunded).as("it would return too much").isEmpty();
        assertThat(refundStatuses()).containsExactly("BOOKING_CANCELLED MANUAL_REQUIRED");
        assertThat(events()).endsWith("refund.failed.v1");
        http.perform(get("/api/v1/admin/refunds").with(finance)).andExpect(jsonPath("$.items[0].byHand").value(true))
                .andExpect(jsonPath("$.items[0].amount").value(50_000)).andExpect(jsonPath("$.items[0].paidAmount").value(PRICE));
        UUID refund = jdbc.sql("SELECT id FROM refund WHERE payment_id = ?").param(payment).query(UUID.class).single();
        json("/api/v1/admin/refunds/" + refund + "/complete", "{\"note\": \"Transfer 7\"}", finance).andExpect(status().isNoContent());
        assertThat(refundStatuses()).containsExactly("BOOKING_CANCELLED COMPLETED");
    }

    @Test
    void aCompanyThatReturnsOnlyEverythingStillReturnsEverything() {
        company.inPart = false;
        paid();
        payments.paidBookingCancelled(booking, PRICE, sale);
        refunds.sendRequested();
        assertThat(company.amounts).containsExactly(PRICE);
    }

    @Test
    void theProviderSeesWhatEachMonthBrought() throws Exception {
        paid();
        // Already the first of June in Tunisia.
        payments.paidBookingCancelled(booking, 50_000, new Sale(provider, UUID.randomUUID(), Instant.parse("2027-05-31T23:30:00Z")));
        payOut(10_000, "month").andExpect(status().isNoContent());
        String page = "/api/v1/provider/earnings/months";
        http.perform(get(page + "?from=2027-05&to=2027-06").with(provider(provider))).andExpect(status().isOk())
                .andExpect(content().json("""
                        {"currency": "TND", "months": [{"month": "2027-06", "sales": 50000, "commission": 7500, "earned": 42500}]}"""));
        http.perform(get(page + "?from=2027-01&to=2027-05").with(provider(provider))).andExpect(jsonPath("$.months").isEmpty());
        http.perform(get(page + "?from=2027-06&to=2027-06").with(provider(UUID.randomUUID()))).andExpect(jsonPath("$.months").isEmpty());
        for (String wrong : List.of("?from=2027-06&to=2027-05", "?from=2025-01&to=2027-05", "?from=june&to=july", "")) {
            http.perform(get(page + wrong).with(provider(provider))).andExpect(status().isBadRequest());
        }
        http.perform(get(page + "?from=2027-06&to=2027-06").with(finance)).andExpect(status().isForbidden());
    }

    @Test
    void theLedgerCannotBeChanged() {
        paid();
        payments.bookingFinished(booking, sale);
        for (String change : List.of("UPDATE ledger_entry SET amount = 1", "DELETE FROM ledger_entry", "TRUNCATE ledger_entry")) {
            assertThatThrownBy(() -> jdbc.sql(change).update()).as(change).isInstanceOf(DataAccessException.class).hasMessageContaining("append-only");
        }
    }

    @Test
    void financeWritesDownATransferAndTheProviderSeesIt() throws Exception {
        paid();
        payments.bookingFinished(booking, sale);
        String account = "/api/v1/admin/earnings/" + provider;
        http.perform(get(account).with(finance)).andExpect(jsonPath("$.balance").value(85_000)).andExpect(jsonPath("$.currency").value("TND"));
        payOut(85_001, "k1").andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("PAYOUT_ABOVE_BALANCE"));
        payOut(0, "k1").andExpect(status().isBadRequest());
        json(account + "/payouts", "{\"amount\": 5, \"note\": \"no key\"}", finance).andExpect(status().isBadRequest());
        payOut(60_000, "k1").andExpect(status().isNoContent());
        payOut(60_000, "k1").andExpect(status().isNoContent());
        payOut(10_000, "k1").andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("IDEMPOTENCY_KEY_REUSED"));
        // The same amount with another reference is another transfer. It must not vanish.
        payOut(60_000, "Transfer 13", "k1").andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("IDEMPOTENCY_KEY_REUSED"));

        RequestPostProcessor owner = provider(provider);
        http.perform(get("/api/v1/provider/earnings").with(owner)).andExpect(jsonPath("$.balance").value(25_000));
        http.perform(get("/api/v1/provider/earnings/entries").with(owner)).andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.items[0].type").value("PAYOUT")).andExpect(jsonPath("$.items[0].amount").value(-60_000))
                .andExpect(jsonPath("$.items[0].note").value("Transfer 12")).andExpect(jsonPath("$.items[1].percent").value(15))
                .andExpect(content().string(not(containsString(customer.toString()))));
        http.perform(get("/api/v1/provider/earnings").with(provider(UUID.randomUUID()))).andExpect(jsonPath("$.balance").value(0));

        UUID payout = jdbc.sql("SELECT id FROM ledger_entry WHERE provider_id = ? AND type = 'PAYOUT'").param(provider).query(UUID.class).single();
        String reversal = "/api/v1/admin/earnings/payouts/" + payout + "/reversal";
        json(reversal, "{\"note\": \"Wrong account\"}", finance).andExpect(status().isNoContent());
        json(reversal, "{\"note\": \"Wrong account\"}", finance).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("PAYOUT_ALREADY_REVERSED"));
        http.perform(get(account).with(finance)).andExpect(jsonPath("$.balance").value(85_000));
        http.perform(get(account + "/entries").with(finance)).andExpect(jsonPath("$.items[1].reversed").value(true));
        assertThat(jdbc.sql("SELECT action || ' ' || detail FROM audit_log WHERE target_id = ? ORDER BY occurred_at").param(provider.toString())
                .query(String.class).list()).containsExactly("PAYOUT_RECORDED 60000 TND: Transfer 12", "PAYOUT_REVERSED 60000 TND: Wrong account");
    }

    @Test
    void onlyFinanceSeesAndPaysAndNeverThemselves() throws Exception {
        paid();
        payments.bookingFinished(booking, sale);
        String account = "/api/v1/admin/earnings/" + provider;
        for (String role : new String[]{"TRAVELER", "PROVIDER", "MODERATOR", "SUPPORT"}) {
            RequestPostProcessor other = user(UUID.randomUUID(), role);
            http.perform(get("/api/v1/admin/earnings").with(other)).andExpect(status().isForbidden());
            http.perform(get(account).with(other)).andExpect(status().isForbidden());
            http.perform(get(account + "/entries").with(other)).andExpect(status().isForbidden());
            json(account + "/payouts", "{\"amount\": 5, \"note\": \"x\"}", other).andExpect(status().isForbidden());
        }
        http.perform(get("/api/v1/provider/earnings").with(finance)).andExpect(status().isForbidden());
        RequestPostProcessor both = jwt().jwt(token -> token.subject(UUID.randomUUID().toString()).claim("provider_id", provider.toString()))
                .authorities(new SimpleGrantedAuthority("ROLE_FINANCE"));
        http.perform(post(account + "/payouts").with(both).header("Idempotency-Key", "own").contentType(MediaType.APPLICATION_JSON)
                .content("{\"amount\": 5, \"note\": \"x\"}")).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("OWN_EARNINGS"));
        http.perform(get("/api/v1/admin/earnings/" + UUID.randomUUID()).with(finance)).andExpect(status().isNotFound());
    }

    @Test
    void identityServiceAsksWhetherAProviderIsOwedAnything() throws Exception {
        String path = "/internal/providers/" + provider + "/obligations";
        for (String role : new String[]{"TRAVELER", "PROVIDER", "FINANCE", "ADMIN"}) {
            http.perform(get(path).with(user(UUID.randomUUID(), role))).andExpect(status().isForbidden());
        }
        RequestPostProcessor checker = user(UUID.randomUUID(), "ACCOUNT_CHECKER");
        http.perform(get(path).with(checker)).andExpect(jsonPath("$.balance").value(0)).andExpect(jsonPath("$.settledBookings").value(0));
        paid();
        payments.bookingFinished(booking, sale);
        http.perform(get(path).with(checker)).andExpect(jsonPath("$.balance").value(85_000)).andExpect(jsonPath("$.settledBookings").value(1));
    }

    @Test
    void twoTransfersAtTheSameMomentNeverPayMoreThanIsOwed() throws Exception {
        paid();
        payments.bookingFinished(booking, sale);
        try (var pool = Executors.newFixedThreadPool(8)) {
            List<Callable<Integer>> clicks = IntStream.range(0, 8).<Callable<Integer>>mapToObj(i ->
                    () -> payOut(50_000, "together-" + i).andReturn().getResponse().getStatus()).toList();
            int accepted = 0;
            for (var answer : pool.invokeAll(clicks)) {
                accepted += answer.get() == 204 ? 1 : 0;
            }
            assertThat(accepted).isOne();
        }
        assertThat(lines()).containsExactly("GROSS 100000", "COMMISSION -15000", "PAYOUT -50000");
    }

    @Test
    void theNameOfTheProviderArrivesThroughKafkaAndAnOlderOneIsIgnored() throws Exception {
        name(4, "Djerba Kayak");
        await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> http.perform(get("/api/v1/admin/earnings/" + provider).with(finance))
                .andExpect(jsonPath("$.businessName").value("Djerba Kayak")));
        name(3, "Old name");
        name(5, "New name");
        await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> http.perform(get("/api/v1/admin/earnings/" + provider).with(finance))
                .andExpect(jsonPath("$.businessName").value("New name")));
        paid();
        payments.bookingFinished(booking, sale);
        http.perform(get("/api/v1/admin/earnings?size=100").with(finance)).andExpect(status().isOk())
                .andExpect(content().string(containsString("New name")));
    }

    private void name(int version, String name) {
        kafka.send("identity.provider.v1", provider.toString(), """
                {"eventId":"%s","eventType":"provider.updated.v1","schemaVersion":1,"aggregateVersion":%d,
                 "payload":{"providerId":"%s","userId":"%s","businessName":"%s","status":"ACTIVE"}}"""
                .formatted(UUID.randomUUID(), version, provider, UUID.randomUUID(), name));
    }

    private void paid() {
        companySays(start(), State.SUCCEEDED);
        assertThat(paymentStatus()).isEqualTo("SUCCEEDED");
    }

    private List<String> lines() {
        return jdbc.sql("SELECT type || ' ' || amount FROM ledger_entry WHERE provider_id = ? ORDER BY sequence").param(provider)
                .query(String.class).list();
    }

    private ResultActions payOut(long amount, String key) throws Exception {
        return payOut(amount, " Transfer 12 ", key);
    }

    private ResultActions payOut(long amount, String note, String key) throws Exception {
        return http.perform(post("/api/v1/admin/earnings/" + provider + "/payouts").with(finance).header("Idempotency-Key", key)
                .contentType(MediaType.APPLICATION_JSON).content("{\"amount\": " + amount + ", \"note\": \"" + note + "\"}"));
    }

    private ResultActions json(String path, String body, RequestPostProcessor who) throws Exception {
        return http.perform(post(path).with(who).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private static RequestPostProcessor user(UUID id, String role) {
        return jwt().jwt(token -> token.subject(id.toString())).authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }

    private static RequestPostProcessor provider(UUID provider) {
        return jwt().jwt(token -> token.subject(UUID.randomUUID().toString()).claim("provider_id", provider.toString()))
                .authorities(new SimpleGrantedAuthority("ROLE_PROVIDER"));
    }
}
