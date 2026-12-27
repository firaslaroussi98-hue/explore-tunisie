package tn.exploretunisia.booking.provider;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import tn.exploretunisia.booking.BookingIntegrationTest;
import tn.exploretunisia.booking.BookingSamples;
import tn.exploretunisia.booking.booking.application.BookingService;
import tn.exploretunisia.booking.provider.application.ProviderClosing;
import tn.exploretunisia.commons.error.DomainException;

import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.awaitility.Awaitility.await;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static tn.exploretunisia.booking.BookingSamples.key;
import static tn.exploretunisia.booking.BookingSamples.people;

/** What a provider who closes the account means for the bookings. */
class ProviderClosingIT extends BookingIntegrationTest {

    @Autowired
    private MockMvc http;
    @Autowired
    private BookingService bookings;
    @Autowired
    private ProviderClosing providers;
    @Autowired
    private BookingSamples samples;
    @Autowired
    private JdbcClient jdbc;
    @Autowired
    private KafkaTemplate<String, String> kafka;

    private final RequestPostProcessor checker = user("ACCOUNT_CHECKER");

    @Test
    void everythingThatIsNotSettledKeepsTheProvider() throws Exception {
        UUID session = samples.session(9), provider = samples.providerOf(session);
        String look = "/internal/providers/" + provider + "/obligations", close = "/internal/providers/" + provider + "/closing";
        for (String role : List.of("TRAVELER", "PROVIDER", "SUPPORT", "ADMIN", "SUPER_ADMIN", "CONTACT_READER")) {
            http.perform(get(look).with(user(role))).andExpect(status().isForbidden());
            http.perform(post(close).with(user(role))).andExpect(status().isForbidden());
        }
        UUID booking = held(session);
        http.perform(post(close).with(checker)).andExpect(status().isOk()).andExpect(jsonPath("$.openBookings").value(1));
        bookings.paymentSucceeded(UUID.randomUUID(), booking, "paid");
        samples.sessionEnded(session, 1);
        http.perform(get(look).with(checker)).andExpect(jsonPath("$.openBookings").value(1));
        bookings.markCompleted(booking, provider);
        http.perform(post(close).with(checker)).andExpect(jsonPath("$.openBookings").value(1));
        assertThat(jdbc.sql("SELECT count(*) FROM provider_pause WHERE provider_id = ?").param(provider).query(Long.class).single()).isZero();
        jdbc.sql("UPDATE booking SET updated_at = now() - interval '11 minutes' WHERE id = ?").param(booking).update();
        http.perform(get(look).with(checker)).andExpect(jsonPath("$.openBookings").value(0))
                .andExpect(jsonPath("$.earnedBookings").value(1));
    }

    @Test
    void onlyBookingsThatBroughtMoneyMustBeSettled() throws Exception {
        UUID session = samples.session(9), provider = samples.providerOf(session);
        UUID unpaid = held(session), given = held(session), half = held(session), kept = held(session);
        for (UUID paid : List.of(given, half, kept)) {
            bookings.paymentSucceeded(UUID.randomUUID(), paid, "paid");
        }
        jdbc.sql("UPDATE booking SET status = 'CANCELLED' WHERE id IN (?, ?, ?, ?)").params(unpaid, given, half, kept).update();
        cancelled(unpaid, null);
        cancelled(given, BookingSamples.PRICE);
        cancelled(half, BookingSamples.PRICE / 2);
        cancelled(kept, 0L);
        http.perform(get("/internal/providers/" + provider + "/obligations").with(checker)).andExpect(jsonPath("$.earnedBookings").value(2));
    }

    private void cancelled(UUID booking, Long refund) {
        jdbc.sql("INSERT INTO booking_cancellation (id, booking_id, requested_by, cancelled_by, cancelled_at, refund_amount) VALUES (gen_random_uuid(), ?, 'test', 'TRAVELER', now(), ?)")
                .params(java.util.Arrays.asList(booking, refund)).update();
    }

    @Test
    void onceNothingIsOpenNobodyBooksUntilTheAccountStaysAfterAll() {
        UUID session = samples.session(9), provider = samples.providerOf(session);
        UUID late = held(session);
        samples.holdEnded(late);
        bookings.expireDueHolds();
        assertThat(providers.stopSelling(provider).open()).isZero();
        assertThat(refused(session)).isEqualTo("ACTIVITY_NOT_AVAILABLE");
        // Money that still comes goes back.
        bookings.paymentSucceeded(UUID.randomUUID(), late, "paid");
        assertThat(samples.bookingEvents(late)).endsWith("booking.refund-required.v1");

        jdbc.sql("UPDATE provider_pause SET paused_until = now() - interval '1 second' WHERE provider_id = ?").param(provider).update();
        held(session);
    }

    @Test
    void aClosedProviderSellsNothingUntilTheAccountIsRestored() {
        UUID session = samples.session(9), provider = samples.providerOf(session);
        send(provider, "CLOSED", 3);
        await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> assertThat(refusal(session)).isEqualTo("ACTIVITY_NOT_AVAILABLE"));
        send(provider, "ACTIVE", 4);
        await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> assertThat(refusal(session)).isNull());
    }

    @Test
    void aBookingAndTheClosingAtTheSameMomentNeverBothSucceed() throws Exception {
        for (int round = 0; round < 10; round++) {
            UUID session = samples.session(5), provider = samples.providerOf(session);
            try (var pool = Executors.newFixedThreadPool(2)) {
                Callable<Boolean> booking = () -> refusal(session) == null;
                Callable<Boolean> closing = () -> providers.stopSelling(provider).open() == 0;
                var both = pool.invokeAll(List.of(booking, closing));
                assertThat(both.get(0).get()).isNotEqualTo(both.get(1).get());
            }
        }
    }

    private void send(UUID provider, String status, int version) {
        kafka.send("identity.provider.v1", provider.toString(), """
                {"eventId":"%s","eventType":"provider.closed.v1","schemaVersion":1,"aggregateVersion":%d,
                 "payload":{"providerId":"%s","userId":"%s","businessName":"X","status":"%s"}}"""
                .formatted(UUID.randomUUID(), version, provider, UUID.randomUUID(), status));
    }

    private UUID held(UUID session) {
        return bookings.create(UUID.randomUUID(), people(session, 1), key()).id();
    }

    private String refused(UUID session) {
        return catchThrowableOfType(DomainException.class, () -> held(session)).errorCode();
    }

    private String refusal(UUID session) {
        try {
            held(session);
            return null;
        } catch (DomainException refused) {
            return refused.errorCode();
        }
    }

    private static RequestPostProcessor user(String role) {
        return jwt().jwt(token -> token.subject(UUID.randomUUID().toString())).authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }
}
