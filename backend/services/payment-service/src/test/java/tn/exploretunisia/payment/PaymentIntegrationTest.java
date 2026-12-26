package tn.exploretunisia.payment;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.core.task.SyncTaskExecutor;
import org.springframework.core.task.TaskExecutor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import tn.exploretunisia.payment.payment.application.AttemptService;
import tn.exploretunisia.payment.payment.application.CheckoutService;
import tn.exploretunisia.payment.payment.application.PaymentService;
import tn.exploretunisia.payment.payment.application.RefundService;
import tn.exploretunisia.payment.payment.application.port.out.PaymentProvider.State;
import tn.exploretunisia.testsupport.TestInfrastructure;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** The whole service on real PostgreSQL. Each test uses its own booking. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Tag("integration")
@Import({ScriptedProvider.class, PaymentIntegrationTest.Synchronous.class})
public abstract class PaymentIntegrationTest {

    protected static final long PRICE = 100_000;

    @TestConfiguration
    static class Synchronous {
        /** Instead of the executor of Spring Boot, which steps back for a bean of this name. */
        @Bean
        TaskExecutor applicationTaskExecutor() {
            return new SyncTaskExecutor();
        }
    }

    @DynamicPropertySource
    static void infrastructure(DynamicPropertyRegistry registry) {
        TestInfrastructure.postgres(registry);
        TestInfrastructure.kafka(registry);
    }

    @Autowired
    protected JdbcClient jdbc;
    @Autowired
    protected ScriptedProvider company;
    @Autowired
    protected PaymentService payments;
    @Autowired
    protected CheckoutService checkouts;
    @Autowired
    protected AttemptService attempts;
    @Autowired
    protected RefundService refunds;

    protected final UUID customer = UUID.randomUUID();
    protected final UUID booking = UUID.randomUUID();
    protected UUID payment;

    @BeforeEach
    void aBookingWaitsForItsPayment() {
        company.reset();
        jdbc.sql("UPDATE payment_attempt SET next_check_at = NULL, attention_since = NULL, provider = 'scripted'").update();
        payments.bookingCreated(booking, customer, PRICE, "TND", Instant.now().plusSeconds(900));
        payment = payments.getByBooking(booking, customer).payment().getId();
    }

    /** @return the company's reference of the newest attempt */
    protected String start() {
        checkouts.start(payment, customer, "fr");
        return newestReference();
    }

    protected String newestReference() {
        return company.references.get(company.started.getLast().attemptId());
    }

    protected void message(String event, String reference, UUID attempt) {
        attempts.receive("scripted", (event + " " + reference + (attempt == null ? "" : " " + attempt)).getBytes(StandardCharsets.UTF_8),
                Map.of("signed", "yes"));
    }

    protected void companySays(String reference, State state) {
        company.answer(reference, state);
        message(UUID.randomUUID().toString(), reference, null);
    }

    protected String paymentStatus() {
        return jdbc.sql("SELECT status FROM payment WHERE id = ?").param(payment).query(String.class).single();
    }

    /** The oldest first. */
    protected List<String> attemptStatuses() {
        return jdbc.sql("SELECT status FROM payment_attempt WHERE payment_id = ? ORDER BY created_at").param(payment).query(String.class).list();
    }

    protected List<String> refundStatuses() {
        return jdbc.sql("SELECT reason || ' ' || status FROM refund WHERE payment_id = ? ORDER BY requested_at").param(payment).query(String.class).list();
    }

    protected List<String> events() {
        return jdbc.sql("SELECT event_type FROM outbox_event WHERE topic = 'payment.payment.v1' AND aggregate_id = ? ORDER BY sequence")
                .param(payment.toString()).query(String.class).list();
    }

    protected void minutesPass(int minutes) {
        for (String change : List.of(
                "UPDATE payment SET expires_at = expires_at - make_interval(mins => :m) WHERE id = :id",
                "UPDATE payment_attempt SET expires_at = expires_at - make_interval(mins => :m), created_at = created_at - make_interval(mins => :m), "
                        + "next_check_at = next_check_at - make_interval(mins => :m), last_checked_at = last_checked_at - make_interval(mins => :m) WHERE payment_id = :id",
                "UPDATE refund SET updated_at = updated_at - make_interval(mins => :m) WHERE payment_id = :id")) {
            jdbc.sql(change).param("m", minutes).param("id", payment).update();
        }
    }
}
