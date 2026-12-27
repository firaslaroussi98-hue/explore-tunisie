package tn.exploretunisia.payment.payment;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import tn.exploretunisia.payment.PaymentIntegrationTest;
import tn.exploretunisia.payment.payment.application.port.out.PaymentProvider.RefusedException;
import tn.exploretunisia.payment.payment.application.port.out.PaymentProvider.State;
import tn.exploretunisia.payment.payment.application.port.out.PaymentProvider.UnavailableException;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class PaymentHttpIT extends PaymentIntegrationTest {

    @Autowired
    private MockMvc http;

    @Test
    void aTravelerPaysAndComesBackToOurOwnPage() throws Exception {
        http.perform(get("/api/v1/payments/by-booking/" + booking).with(user(customer, "TRAVELER"))).andExpect(status().isOk())
                .andExpect(jsonPath("$.amount").value(PRICE)).andExpect(jsonPath("$.available").value(true))
                .andExpect(jsonPath("$.lastAttempt").doesNotExist()).andExpect(jsonPath("$.refunds.length()").value(0));
        http.perform(post("/api/v1/payments/" + payment + "/checkout").with(user(customer, "TRAVELER"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"language\": \"ar\", \"returnUrl\": \"https://evil.test\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.checkoutUrl").value("https://pay.test/" + newestReference()));
        assertThat(company.started.getLast().returnUrl()).isEqualTo("http://localhost:8080/ar/bookings/" + booking + "?payment=return");
        company.answer(newestReference(), State.SUCCEEDED);
        http.perform(post("/api/v1/payments/" + payment + "/check").with(user(customer, "TRAVELER"))).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUCCEEDED")).andExpect(jsonPath("$.lastAttempt").value("SUCCEEDED"));
        http.perform(post("/api/v1/payments/" + payment + "/checkout").with(user(customer, "TRAVELER"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"language\": \"../evil\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void someoneElsesPaymentDoesNotExist() throws Exception {
        RequestPostProcessor other = user(UUID.randomUUID(), "TRAVELER");
        http.perform(get("/api/v1/payments/by-booking/" + booking).with(other)).andExpect(status().isNotFound());
        http.perform(post("/api/v1/payments/" + payment + "/check").with(other)).andExpect(status().isNotFound());
        http.perform(post("/api/v1/payments/" + payment + "/checkout").with(other)
                .contentType(MediaType.APPLICATION_JSON).content("{\"language\": \"fr\"}")).andExpect(status().isNotFound());
        http.perform(get("/api/v1/payments/by-booking/" + booking)).andExpect(status().isUnauthorized());
        assertThat(company.started).isEmpty();
    }

    @Test
    void aForgedMessageIsRefusedAndNotStored() throws Exception {
        String reference = start();
        company.answer(reference, State.SUCCEEDED);
        String event = UUID.randomUUID().toString();
        http.perform(post("/api/v1/webhooks/payments/scripted").content(event + " " + reference))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("WEBHOOK_VERIFICATION_FAILED"));
        assertThat(jdbc.sql("SELECT count(*) FROM payment_webhook_event WHERE event_id = ?").param(event).query(Long.class).single()).isZero();
        assertThat(paymentStatus()).isEqualTo("PENDING");
        http.perform(post("/api/v1/webhooks/payments/scripted").header("signed", "yes").content("x".repeat(70_000)))
                .andExpect(status().isContentTooLarge());
        http.perform(post("/api/v1/webhooks/payments/other").header("signed", "yes").content(event + " " + reference)).andExpect(status().isNotFound());
        for (int i = 0; i < 2; i++) {
            http.perform(post("/api/v1/webhooks/payments/scripted").header("signed", "yes").content(event + " " + reference))
                    .andExpect(status().isNoContent());
        }
        http.perform(post("/api/v1/webhooks/payments/scripted").header("signed", "yes").content(UUID.randomUUID() + " unknown-reference"))
                .andExpect(status().isNoContent());
        assertThat(paymentStatus()).isEqualTo("SUCCEEDED");
    }

    @Test
    void financeClearsAPaymentWithoutSeeingWhoPaid() throws Exception {
        start();
        company.statusFails = new UnavailableException("down");
        minutesPass(50);
        attempts.checkDue();
        UUID attempt = company.started.getLast().attemptId();
        UUID staff = UUID.randomUUID();
        String path = "/api/v1/admin/payments/to-check";
        http.perform(get(path).with(user(staff, "FINANCE"))).andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1)).andExpect(jsonPath("$.items[0].bookingId").value(booking.toString()))
                .andExpect(jsonPath("$.items[0].problem").value("NO_ANSWER"))
                .andExpect(content().string(not(containsString(customer.toString()))));
        for (String role : new String[]{"TRAVELER", "PROVIDER", "MODERATOR", "SUPPORT"}) {
            http.perform(get(path).with(user(staff, role))).andExpect(status().isForbidden());
        }
        http.perform(post(path + "/" + attempt + "/check").with(user(staff, "FINANCE"))).andExpect(status().isNoContent());
        http.perform(post(path + "/" + attempt + "/close").with(user(staff, "FINANCE")).contentType(MediaType.APPLICATION_JSON)
                .content("{\"note\": \" \"}")).andExpect(status().isBadRequest());
        http.perform(post(path + "/" + attempt + "/close").with(user(customer, "FINANCE")).contentType(MediaType.APPLICATION_JSON)
                .content("{\"note\": \"mine\"}")).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("OWN_PAYMENT"));
        http.perform(post(path + "/" + attempt + "/close").with(user(staff, "FINANCE")).contentType(MediaType.APPLICATION_JSON)
                .content("{\"note\": \"Not paid, says their portal\"}")).andExpect(status().isNoContent());
        http.perform(post(path + "/" + attempt + "/close").with(user(staff, "FINANCE")).contentType(MediaType.APPLICATION_JSON)
                .content("{\"note\": \"again\"}")).andExpect(status().isConflict());
        http.perform(get(path).with(user(staff, "FINANCE"))).andExpect(jsonPath("$.items.length()").value(0));
        assertThat(attemptStatuses()).containsExactly("FAILED");
        assertThat(audited(attempt)).containsExactly("PAYMENT_CHECKED", "PAYMENT_ATTEMPT_CLOSED");
        // Should the money come after all, it still counts.
        company.statusFails = null;
        companySays(newestReference(), State.SUCCEEDED);
        assertThat(paymentStatus()).isEqualTo("SUCCEEDED");
    }

    @Test
    void financeHandlesARefundThatDidNotWork() throws Exception {
        jdbc.sql("UPDATE refund SET status = 'COMPLETED' WHERE status <> 'COMPLETED'").update();
        companySays(start(), State.SUCCEEDED);
        payments.bookingCancelled(booking);
        company.refundFails = new RefusedException("no");
        refunds.sendRequested();
        UUID refund = jdbc.sql("SELECT id FROM refund WHERE payment_id = ?").param(payment).query(UUID.class).single();
        RequestPostProcessor finance = user(UUID.randomUUID(), "FINANCE");
        String path = "/api/v1/admin/refunds";
        http.perform(get(path).with(finance)).andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].status").value("FAILED")).andExpect(jsonPath("$.items[0].reason").value("BOOKING_CANCELLED"))
                .andExpect(content().string(not(containsString(customer.toString()))));
        // The traveler is told that the money is on its way back, not about our problem.
        http.perform(get("/api/v1/payments/by-booking/" + booking).with(user(customer, "TRAVELER")))
                .andExpect(jsonPath("$.refunds[0].amount").value(PRICE)).andExpect(jsonPath("$.refunds[0].completedAt").doesNotExist());
        // Whoever paid may work in finance, but not on this one.
        RequestPostProcessor own = user(customer, "FINANCE");
        http.perform(post(path + "/" + refund + "/send-again").with(own)).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("OWN_PAYMENT"));
        http.perform(post(path + "/" + refund + "/complete").with(own).contentType(MediaType.APPLICATION_JSON)
                .content("{\"note\": \"mine\"}")).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("OWN_PAYMENT"));
        http.perform(post(path + "/" + refund + "/send-again").with(finance)).andExpect(status().isNoContent());
        http.perform(post(path + "/" + refund + "/send-again").with(finance)).andExpect(status().isConflict());
        refunds.sendRequested();
        assertThat(company.refunded).hasSize(2);
        http.perform(post(path + "/" + refund + "/complete").with(finance).contentType(MediaType.APPLICATION_JSON)
                .content("{\"note\": \"Bank transfer 123\"}")).andExpect(status().isNoContent());
        http.perform(post(path + "/" + refund + "/complete").with(finance).contentType(MediaType.APPLICATION_JSON)
                .content("{\"note\": \"Bank transfer 123\"}")).andExpect(status().isConflict());
        http.perform(post(path + "/" + refund + "/complete").with(user(customer, "TRAVELER")).contentType(MediaType.APPLICATION_JSON)
                .content("{\"note\": \"mine\"}")).andExpect(status().isForbidden());
        assertThat(refundStatuses()).containsExactly("BOOKING_CANCELLED COMPLETED");
        assertThat(audited(refund)).containsExactly("REFUND_SENT_AGAIN", "REFUND_COMPLETED_BY_HAND");
        http.perform(get(path + "?status=COMPLETED").with(finance)).andExpect(jsonPath("$.totalElements").isNumber());
    }

    /** identity-service asks before it closes an account. */
    @Test
    void openMoneyIsCountedForTheClosingOfAnAccount() throws Exception {
        String path = "/internal/customers/" + customer + "/obligations";
        RequestPostProcessor checker = user(UUID.randomUUID(), "ACCOUNT_CHECKER");
        for (String role : new String[]{"TRAVELER", "SUPPORT", "ADMIN", "SUPER_ADMIN", "CONTACT_READER"}) {
            http.perform(get(path).with(user(customer, role))).andExpect(status().isForbidden());
        }
        http.perform(get(path).with(checker)).andExpect(jsonPath("$.openPayments").value(0)).andExpect(jsonPath("$.openRefunds").value(0));
        String reference = start();
        http.perform(get(path).with(checker)).andExpect(jsonPath("$.openPayments").value(1));
        companySays(reference, State.SUCCEEDED);
        http.perform(get(path).with(checker)).andExpect(jsonPath("$.openPayments").value(0));
        payments.bookingCancelled(booking);
        http.perform(get(path).with(checker)).andExpect(jsonPath("$.openRefunds").value(1));
        jdbc.sql("UPDATE refund SET status = 'FAILED' WHERE payment_id = ?").param(payment).update();
        http.perform(get(path).with(checker)).andExpect(jsonPath("$.openRefunds").value(1));
        jdbc.sql("UPDATE refund SET status = 'COMPLETED' WHERE payment_id = ?").param(payment).update();
        http.perform(get(path).with(checker)).andExpect(jsonPath("$.openRefunds").value(0));
    }

    private java.util.List<String> audited(UUID target) {
        return jdbc.sql("SELECT action FROM audit_log WHERE target_id = ? ORDER BY occurred_at").param(target.toString()).query(String.class).list();
    }

    private static RequestPostProcessor user(UUID id, String role) {
        return jwt().jwt(token -> token.subject(id.toString())).authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }
}
