package tn.exploretunisia.payment.earnings;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import tn.exploretunisia.payment.PaymentIntegrationTest;
import tn.exploretunisia.payment.earnings.application.port.out.PayoutAccounts;
import tn.exploretunisia.payment.earnings.domain.BankAccount;
import tn.exploretunisia.payment.earnings.domain.Payee;
import tn.exploretunisia.payment.earnings.domain.Sale;
import tn.exploretunisia.payment.payment.application.port.out.PaymentProvider.State;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Where the money of a provider goes: who may read it, who may change it, and what stays when they leave. */
class PayoutAccountIT extends PaymentIntegrationTest {

    private static final String MINE = "/api/v1/provider/payout-account";
    private static final String RIB = "10006035183598478831";

    @Autowired
    private MockMvc http;
    @Autowired
    private PayoutAccounts accounts;
    @Autowired
    private KafkaTemplate<String, String> kafka;

    private final UUID provider = UUID.randomUUID();
    private final String opening = "/api/v1/admin/earnings/" + provider + "/payout-account/opening";
    private final RequestPostProcessor finance = user("FINANCE", null, null);
    private final RequestPostProcessor owner = user("PROVIDER", provider, Instant.now());

    @Test
    void theProviderSavesItAndOnlyTheLastDigitsAreEverShown() throws Exception {
        http.perform(get(MINE).with(owner)).andExpect(status().isOk()).andExpect(jsonPath("$.lastDigits").doesNotExist())
                .andExpect(jsonPath("$.freshLogin").value(true));
        save(RIB, owner).andExpect(status().isOk()).andExpect(jsonPath("$.lastDigits").value("8831"));
        String shown = http.perform(get(MINE).with(owner)).andReturn().getResponse().getContentAsString();
        assertThat(shown).contains("8831").doesNotContain("100060", "Amel");
        http.perform(get(MINE).with(user("PROVIDER", UUID.randomUUID(), Instant.now()))).andExpect(jsonPath("$.lastDigits").doesNotExist());

        save(RIB.replace("88", "89"), owner).andExpect(status().is4xxClientError()).andExpect(jsonPath("$.code").value("INVALID_ACCOUNT_NUMBER"));
        assertThat(jdbc.sql("SELECT payload FROM outbox_event WHERE topic = 'payment.provider.v1' AND aggregate_id = ?").param(provider.toString())
                .query(String.class).list()).singleElement().asString().contains("provider.payout-account-changed.v1").doesNotContain("8831", "Amel");
    }

    @Test
    void anOldLoginChangesNothing() throws Exception {
        for (Instant login : new Instant[]{null, Instant.now().minusSeconds(301)}) {
            save(RIB, user("PROVIDER", provider, login)).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("LOGIN_AGAIN"));
        }
        assertThat(rows()).isZero();
        for (String role : new String[]{"TRAVELER", "FINANCE", "ADMIN", "SUPER_ADMIN"}) {
            save(RIB, user(role, provider, Instant.now())).andExpect(status().isForbidden());
        }
    }

    @Test
    void onlyFinanceOpensItAndEveryOpeningIsWrittenDown() throws Exception {
        http.perform(post(opening).with(finance)).andExpect(status().isNotFound());
        save(RIB, owner);
        for (String role : new String[]{"TRAVELER", "PROVIDER", "MODERATOR", "SUPPORT", "ADMIN", "SUPER_ADMIN"}) {
            http.perform(post(opening).with(user(role, null, Instant.now()))).andExpect(status().isForbidden());
        }
        http.perform(post(opening).with(user("FINANCE", provider, null))).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("OWN_EARNINGS"));
        assertThat(openings()).isZero();
        for (int time = 1; time <= 2; time++) {
            http.perform(post(opening).with(finance)).andExpect(status().isOk()).andExpect(jsonPath("$.iban").value("TN59" + RIB))
                    .andExpect(jsonPath("$.holder").value("Amel Tours")).andExpect(jsonPath("$.version").value(1))
                    .andExpect(header().string("Cache-Control", containsString("no-store")));
            assertThat(openings()).isEqualTo(time);
        }
    }

    /** Finance pays the number it sees, and the version says which one that was. */
    @Test
    void theVersionAlwaysBelongsToTheNumberThatWasOpened() throws Exception {
        accounts.save(Payee.provider(provider), BankAccount.of("Odd", RIB), Instant.now());
        try (var pool = Executors.newSingleThreadExecutor()) {
            Future<?> changes = pool.submit(() -> {
                for (int version = 2; version <= 400; version++) {
                    accounts.save(Payee.provider(provider), BankAccount.of(version % 2 == 0 ? "Even" : "Odd", RIB), Instant.now());
                }
            });
            while (!changes.isDone()) {
                var opened = accounts.open(Payee.provider(provider)).orElseThrow();
                assertThat(opened.account().holder()).isEqualTo(opened.summary().version() % 2 == 0 ? "Even" : "Odd");
            }
            changes.get();
        }
    }

    @Test
    void neitherTheDatabaseNorItsHistoryShowsTheNumber() throws Exception {
        save(RIB, owner);
        save(RIB, owner);
        byte[] sealed = sealed(provider);
        assertThat(new String(sealed, StandardCharsets.ISO_8859_1)).doesNotContain("10006035", "Amel");
        assertThat(jdbc.sql("SELECT data::text FROM record_history WHERE row_id = ?").param(provider.toString()).query(String.class).list())
                .singleElement().asString().doesNotContain("8831", "sealed");

        UUID thief = UUID.randomUUID();
        save(RIB, user("PROVIDER", thief, Instant.now()));
        jdbc.sql("UPDATE payout_account SET sealed = ? WHERE provider_id = ?").params(sealed(thief), provider).update();
        http.perform(post(opening).with(finance)).andExpect(status().is5xxServerError())
                .andExpect(content().string(org.hamcrest.Matchers.not(containsString("TN59"))));
        assertThat(openings()).as("nothing was read").isZero();
    }

    @Test
    void aPayoutKnowsWhereItWentAndNeverGoesToAnAccountThatWasChanged() throws Exception {
        earned();
        save(RIB, owner);
        payOut(10_000, "1", "a").andExpect(status().isNoContent());
        save("TN59 1000 6035 1835 9847 8831", owner);
        payOut(10_000, "1", "b").andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("PAYOUT_ACCOUNT_CHANGED"));
        payOut(5_000, "null", "c").andExpect(status().isNoContent());
        http.perform(get("/api/v1/provider/earnings/entries").with(owner)).andExpect(jsonPath("$.items[1].accountDigits").value("8831"))
                .andExpect(jsonPath("$.items[0].accountDigits").doesNotExist());
        http.perform(get("/api/v1/admin/earnings/" + provider).with(finance)).andExpect(jsonPath("$.accountDigits").value("8831"));
    }

    @Test
    void theProviderDownloadsAStatement() throws Exception {
        earned();
        payOut(10_000, "null", "a");
        YearMonth now = YearMonth.now(ZoneId.of("Africa/Tunis"));
        String path = "/api/v1/provider/earnings/statement?language=en&from=" + now + "&to=" + now;
        http.perform(get(path).with(owner)).andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", "attachment; filename=\"statement-" + now + "-" + now + ".csv\""))
                .andExpect(content().contentType("text/csv;charset=UTF-8"))
                .andExpect(content().string(containsString("\"Balance at the end of the period\";;;;;75.000")))
                .andExpect(content().string(org.hamcrest.Matchers.not(containsString(customer.toString()))));
        YearMonth next = now.plusMonths(1);
        http.perform(get("/api/v1/provider/earnings/statement?from=" + next + "&to=" + next).with(owner))
                .andExpect(content().string(containsString("\"Solde au début de la période\";;;;;75,000")));
        http.perform(get(path).with(user("PROVIDER", UUID.randomUUID(), null))).andExpect(content().string(containsString("period\";;;;;0.000")));
        http.perform(get(path.replace("=en", "=de")).with(owner)).andExpect(status().isBadRequest());
        http.perform(get(path).with(finance)).andExpect(status().isForbidden());
    }

    @Test
    void theBankDetailsAreErasedWithTheProviderAndTheAmountsStay() throws Exception {
        earned();
        save(RIB, owner);
        kafka.send("identity.provider.v1", provider.toString(), """
                {"eventId":"%s","eventType":"provider.erased.v1","schemaVersion":1,"aggregateVersion":9,
                 "payload":{"providerId":"%s","userId":"%s","businessName":"-","status":"CLOSED"}}"""
                .formatted(UUID.randomUUID(), provider, UUID.randomUUID()));
        await().atMost(Duration.ofSeconds(30)).until(() -> rows() == 0);
        assertThat(jdbc.sql("SELECT count(*) FROM ledger_entry WHERE provider_id = ?").param(provider).query(Long.class).single()).isEqualTo(2);
    }

    private void earned() {
        companySays(start(), State.SUCCEEDED);
        payments.bookingFinished(booking, new Sale(provider, UUID.randomUUID(), Instant.now()));
    }

    private long rows() {
        return jdbc.sql("SELECT count(*) FROM payout_account WHERE provider_id = ?").param(provider).query(Long.class).single();
    }

    private byte[] sealed(UUID of) {
        return jdbc.sql("SELECT sealed FROM payout_account WHERE provider_id = ?").param(of).query((row, n) -> row.getBytes(1)).single();
    }

    private long openings() {
        return jdbc.sql("SELECT count(*) FROM audit_log WHERE target_id = ? AND action = 'PAYOUT_ACCOUNT_OPENED'").param(provider.toString())
                .query(Long.class).single();
    }

    private ResultActions save(String number, RequestPostProcessor who) throws Exception {
        return http.perform(put(MINE).with(who).contentType(MediaType.APPLICATION_JSON)
                .content("{\"holder\": \"Amel Tours\", \"number\": \"" + number + "\"}"));
    }

    private ResultActions payOut(long amount, String version, String key) throws Exception {
        return http.perform(post("/api/v1/admin/earnings/" + provider + "/payouts").with(finance).header("Idempotency-Key", key)
                .contentType(MediaType.APPLICATION_JSON).content("{\"amount\": " + amount + ", \"note\": \"Transfer\", \"accountVersion\": " + version + "}"));
    }

    private static RequestPostProcessor user(String role, UUID provider, Instant login) {
        return jwt().jwt(token -> {
            token.subject(UUID.randomUUID().toString());
            if (provider != null) {
                token.claim("provider_id", provider.toString());
            }
            if (login != null) {
                token.claim("auth_time", login);
            }
        }).authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }
}
