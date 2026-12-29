package tn.exploretunisia.payment.rate;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import tn.exploretunisia.commons.work.WaitingWork;
import tn.exploretunisia.commons.work.WaitingWorkCounter;
import tn.exploretunisia.payment.PaymentIntegrationTest;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** The rate behind "about 30 euros": who may change it, typing mistakes, and when it is too old to be shown. */
class EuroRateIT extends PaymentIntegrationTest {

    private static final String PUBLIC = "/api/v1/euro-rate";
    private static final String STAFF = "/api/v1/admin/euro-rates";

    @Autowired
    private MockMvc http;
    @Autowired
    private WaitingWorkCounter waiting;

    @BeforeEach
    void noRateYet() {
        // Only a test may empty it: the trigger refuses it to the program.
        jdbc.sql("ALTER TABLE euro_rate DISABLE TRIGGER euro_rate_append_only").update();
        jdbc.sql("DELETE FROM euro_rate").update();
        jdbc.sql("ALTER TABLE euro_rate ENABLE TRIGGER euro_rate_append_only").update();
    }

    @Test
    void financeEntersItAndEverybodyReadsIt() throws Exception {
        http.perform(get(PUBLIC)).andExpect(status().isOk()).andExpect(jsonPath("$.millimesPerEuro").doesNotExist());
        UUID who = UUID.randomUUID();
        enter(3380, false, user("FINANCE", who)).andExpect(status().isOk()).andExpect(jsonPath("$.millimesPerEuro").value(3380));
        http.perform(get(PUBLIC)).andExpect(jsonPath("$.millimesPerEuro").value(3380)).andExpect(jsonPath("$.validUntil").exists())
                .andExpect(jsonPath("$.enteredBy").doesNotExist());
        assertThat(jdbc.sql("SELECT detail FROM audit_log WHERE actor_id = ? AND action = 'EURO_RATE_CHANGED'").param(who).query(String.class).single())
                .contains("3380");
    }

    @Test
    void nobodyElseChangesIt() throws Exception {
        for (String role : new String[]{"TRAVELER", "PROVIDER", "MODERATOR", "SUPPORT", "ADMIN", "SUPER_ADMIN"}) {
            enter(3380, false, user(role, UUID.randomUUID())).andExpect(status().isForbidden());
        }
        http.perform(post(STAFF).contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isUnauthorized());
        http.perform(get(STAFF).with(user("SUPPORT", UUID.randomUUID()))).andExpect(status().isForbidden());
        http.perform(get(STAFF).with(user("ADMIN", UUID.randomUUID()))).andExpect(status().isOk());
        assertThat(rows()).isZero();
    }

    @Test
    void aBigChangeNeedsASecondLook() throws Exception {
        RequestPostProcessor finance = user("FINANCE", UUID.randomUUID());
        for (int impossible : new int[]{-3380, 0, 338, 33_800}) {
            enter(impossible, true, finance).andExpect(status().isBadRequest());
        }
        enter(3000, false, finance).andExpect(status().isOk());
        enter(3300, false, finance).andExpect(status().isOk());
        enter(3631, false, finance).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("EURO_RATE_UNUSUAL"))
                .andExpect(jsonPath("$.previous").value(3300));
        enter(2969, false, finance).andExpect(status().isConflict());
        http.perform(get(PUBLIC)).andExpect(jsonPath("$.millimesPerEuro").value(3300));
        enter(3631, true, finance).andExpect(status().isOk());
        http.perform(get(STAFF).with(finance)).andExpect(jsonPath("$.items[*].millimesPerEuro").value(org.hamcrest.Matchers.contains(3631, 3300, 3000)));
    }

    @Test
    void anOldRateIsNotShownAndFinanceIsRemindedBefore() throws Exception {
        assertThat(waits()).as("euros were never switched on").isZero();
        enter(3380, false, user("FINANCE", UUID.randomUUID()));
        assertThat(waits()).isZero();
        aged("9 days 23 hours");
        assertThat(waits()).isZero();
        aged("10 days 1 hour");
        assertThat(waits()).isEqualTo(1);
        http.perform(get(PUBLIC)).andExpect(jsonPath("$.millimesPerEuro").value(3380));
        aged("14 days 1 minute");
        http.perform(get(PUBLIC)).andExpect(status().isOk()).andExpect(jsonPath("$.millimesPerEuro").doesNotExist());
        assertThat(waits()).isEqualTo(1);
        enter(3380, false, user("FINANCE", UUID.randomUUID())).andExpect(status().isOk());
        http.perform(get(PUBLIC)).andExpect(jsonPath("$.millimesPerEuro").value(3380));
        assertThat(waits()).as("the same rate again is a new one").isZero();
    }

    @Test
    void nothingChangesAnOldRate() throws Exception {
        enter(3380, false, user("FINANCE", UUID.randomUUID()));
        for (String change : new String[]{"UPDATE euro_rate SET millimes_per_euro = 3000", "DELETE FROM euro_rate", "TRUNCATE euro_rate"}) {
            assertThatThrownBy(() -> jdbc.sql(change).update()).hasMessageContaining("append-only");
        }
    }

    private void aged(String age) {
        jdbc.sql("ALTER TABLE euro_rate DISABLE TRIGGER euro_rate_append_only").update();
        jdbc.sql("UPDATE euro_rate SET entered_at = now() - CAST(? AS interval)").param(age).update();
        jdbc.sql("ALTER TABLE euro_rate ENABLE TRIGGER euro_rate_append_only").update();
    }

    private int waits() {
        return waiting.count().stream().filter(work -> work.work().equals("euro-rate")).mapToInt(WaitingWork.Counted::count).sum();
    }

    private int rows() {
        return jdbc.sql("SELECT count(*) FROM euro_rate").query(Integer.class).single();
    }

    private ResultActions enter(int millimes, boolean confirmed, RequestPostProcessor who) throws Exception {
        return http.perform(post(STAFF).with(who).contentType(MediaType.APPLICATION_JSON)
                .content("{\"millimesPerEuro\": %d, \"confirmed\": %s}".formatted(millimes, confirmed)));
    }

    private static RequestPostProcessor user(String role, UUID id) {
        return jwt().jwt(token -> token.subject(id.toString())).authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }
}
