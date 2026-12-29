package tn.exploretunisia.booking.partner;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import tn.exploretunisia.booking.BookingIntegrationTest;
import tn.exploretunisia.booking.BookingSamples;
import tn.exploretunisia.booking.booking.adapter.in.web.dto.CreateBookingRequest;
import tn.exploretunisia.booking.booking.application.BookingService;
import tn.exploretunisia.booking.partner.application.Referrals;

import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static tn.exploretunisia.booking.BookingSamples.key;
import static tn.exploretunisia.booking.BookingSamples.people;

/** Which hotel brought a booking. It decides about money, so everything unclear counts for nobody. */
class ReferralIT extends BookingIntegrationTest {

    @Autowired
    private MockMvc http;
    @Autowired
    private BookingService bookings;
    @Autowired
    private Referrals referrals;
    @Autowired
    private BookingSamples samples;
    @Autowired
    private JdbcClient jdbc;
    @Autowired
    private KafkaTemplate<String, String> kafka;

    private final UUID partner = UUID.randomUUID();
    private final UUID hotelier = UUID.randomUUID();
    private final String code = code();

    @Test
    void theHotelBehindTheLinkIsWrittenDownAndAnnounced() {
        changed("ACTIVE", 1);
        UUID booking = booked(UUID.randomUUID(), code);
        assertThat(partnerOf(booking)).isEqualTo(partner);
        assertThat(announced(booking)).containsExactly(partner.toString());
        bookings.paymentSucceeded(UUID.randomUUID(), booking, "paid");
        assertThat(announced(booking)).as("every event has the whole state").containsExactly(partner.toString(), partner.toString());

        UUID direct = booked(UUID.randomUUID(), null);
        assertThat(partnerOf(direct)).isNull();
        assertThat(jdbc.sql("SELECT payload::text FROM outbox_event WHERE aggregate_id = ?").param(direct.toString()).query(String.class).list())
                .noneMatch(payload -> payload.contains("partnerId"));
    }

    @Test
    void nobodyEarnsOnTheirOwnBookingOrWithACodeThatDoesNotWork() {
        changed("ACTIVE", 1);
        assertThat(partnerOf(booked(hotelier, code))).as("the hotel itself").isNull();
        assertThat(partnerOf(booked(UUID.randomUUID(), code()))).as("unknown").isNull();
        UUID before = booked(UUID.randomUUID(), code);
        for (String state : List.of("SUSPENDED", "CLOSED")) {
            changed(state, state.equals("SUSPENDED") ? 2 : 3);
            assertThat(partnerOf(booked(UUID.randomUUID(), code))).as(state).isNull();
        }
        assertThat(partnerOf(before)).as("earlier bookings are still paid").isEqualTo(partner);
    }

    @Test
    void anOlderEventAndARepeatedOneChangeNothing() {
        changed("SUSPENDED", 5);
        changed("ACTIVE", 4);
        assertThat(partnerOf(booked(UUID.randomUUID(), code))).isNull();
    }

    @Test
    void theEventsOfIdentityArrive() {
        kafka.send("identity.partner.v1", partner.toString(), """
                {"eventId":"%s","eventType":"partner.accepted.v1","schemaVersion":1,"aggregateVersion":1,
                 "payload":{"partnerId":"%s","userId":"%s","name":"Dar","code":"%s","status":"ACTIVE"}}"""
                .formatted(UUID.randomUUID(), partner, hotelier, code));
        await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> assertThat(partnerOf(booked(UUID.randomUUID(), code))).isEqualTo(partner));
        // Refused before it ever had a code.
        UUID refused = UUID.randomUUID();
        kafka.send("identity.partner.v1", refused.toString(), """
                {"eventId":"%s","eventType":"partner.refused.v1","schemaVersion":1,"aggregateVersion":1,
                 "payload":{"partnerId":"%s","userId":"%s","name":"Dar","code":null,"status":"REFUSED"}}"""
                .formatted(UUID.randomUUID(), refused, UUID.randomUUID()));
        await().atMost(Duration.ofSeconds(30)).until(() -> jdbc.sql("SELECT count(*) FROM partner_copy WHERE partner_id = ?").param(refused)
                .query(Long.class).single() == 1);
        assertThat(jdbc.sql("SELECT to_jsonb(p)::text FROM partner_copy p WHERE partner_id = ?").param(partner).query(String.class).single())
                .as("the name is not needed here").doesNotContain("Dar");
    }

    @Test
    void aRequestWithAStrangeCodeIsRefusedAndTheAnswersNeverNameTheHotel() throws Exception {
        changed("ACTIVE", 1);
        UUID session = samples.session(9);
        var traveler = user(UUID.randomUUID(), "TRAVELER");
        http.perform(post("/api/v1/bookings").with(traveler).header("Idempotency-Key", key()).contentType(MediaType.APPLICATION_JSON)
                .content(body(session, "'; DROP"))).andExpect(status().isBadRequest());
        http.perform(post("/api/v1/bookings").with(traveler).header("Idempotency-Key", key()).contentType(MediaType.APPLICATION_JSON)
                .content(body(session, code))).andExpect(status().is2xxSuccessful())
                .andExpect(result -> assertThat(result.getResponse().getContentAsString()).doesNotContain(partner.toString(), code));
    }

    @Test
    void aLatePaymentCountsForTheHotelOnlyIfItStillWorksWithUs() {
        changed("ACTIVE", 1);
        UUID still = booked(UUID.randomUUID(), code), gone = booked(UUID.randomUUID(), code);
        samples.holdEnded(still);
        samples.holdEnded(gone);
        bookings.expireDueHolds();
        bookings.paymentSucceeded(UUID.randomUUID(), still, "paid");
        assertThat(partnerOf(still)).isEqualTo(partner);
        assertThat(referrals.stop(partner).open()).as("a paid booking to come").isOne();
        changed("SUSPENDED", 2);
        bookings.paymentSucceeded(UUID.randomUUID(), gone, "paid");
        assertThat(samples.bookingEvents(gone)).endsWith("booking.confirmed.v1");
        assertThat(partnerOf(gone)).isNull();
    }

    @Test
    void onlyWhatIsNotOverKeepsTheHotelAndOnlyWhatTookPlaceEarns() throws Exception {
        changed("ACTIVE", 1);
        String look = "/internal/partners/" + partner + "/obligations", close = "/internal/partners/" + partner + "/closing";
        for (String role : List.of("TRAVELER", "PROVIDER", "PARTNER", "SUPPORT", "ADMIN", "SUPER_ADMIN", "CONTACT_READER")) {
            http.perform(get(look).with(user(UUID.randomUUID(), role))).andExpect(status().isForbidden());
            http.perform(post(close).with(user(UUID.randomUUID(), role))).andExpect(status().isForbidden());
        }
        var checker = user(UUID.randomUUID(), "ACCOUNT_CHECKER");
        UUID booking = booked(UUID.randomUUID(), code), cancelled = booked(UUID.randomUUID(), code);
        http.perform(post(close).with(checker)).andExpect(jsonPath("$.openBookings").value(2)).andExpect(jsonPath("$.earnedBookings").value(0));
        jdbc.sql("UPDATE booking SET status = 'CANCELLED' WHERE id = ?").param(cancelled).update();
        jdbc.sql("UPDATE booking SET status = 'NO_SHOW' WHERE id = ?").param(booking).update();
        http.perform(get(look).with(checker)).andExpect(jsonPath("$.openBookings").value(1));
        jdbc.sql("UPDATE booking SET updated_at = now() - interval '11 minutes' WHERE id = ?").param(booking).update();
        assertThat(partnerOf(booked(UUID.randomUUID(), code))).as("looking stops nothing").isEqualTo(partner);
        jdbc.sql("DELETE FROM booking_status_history h USING booking b WHERE b.id = h.booking_id AND b.status = 'PENDING_PAYMENT' AND b.partner_id = ?").param(partner).update();
        jdbc.sql("DELETE FROM booking WHERE status = 'PENDING_PAYMENT' AND partner_id = ?").param(partner).update();
        http.perform(post(close).with(checker)).andExpect(jsonPath("$.openBookings").value(0)).andExpect(jsonPath("$.earnedBookings").value(1));

        assertThat(partnerOf(booked(UUID.randomUUID(), code))).as("while the account is closing").isNull();
        jdbc.sql("UPDATE partner_pause SET paused_until = now() - interval '1 second' WHERE partner_id = ?").param(partner).update();
        assertThat(partnerOf(booked(UUID.randomUUID(), code))).as("it stayed after all").isEqualTo(partner);
    }

    /** Either the closing counts the booking, or the booking counts for nobody. */
    @Test
    void aBookingAndTheClosingAtTheSameMomentNeverBothSucceed() throws Exception {
        for (int round = 1; round <= 10; round++) {
            UUID hotel = UUID.randomUUID();
            String its = code();
            referrals.partnerChanged(UUID.randomUUID(), 1, hotel, UUID.randomUUID(), its, "ACTIVE");
            UUID session = samples.session(5);
            try (var pool = Executors.newFixedThreadPool(2)) {
                Callable<Boolean> booking = () -> partnerOf(bookings.create(UUID.randomUUID(), with(session, its), key()).id()) != null;
                Callable<Boolean> closing = () -> referrals.stop(hotel).open() == 0;
                var both = pool.invokeAll(List.of(booking, closing));
                assertThat(both.get(0).get()).isNotEqualTo(both.get(1).get());
            }
        }
    }

    private void changed(String status, long version) {
        referrals.partnerChanged(UUID.randomUUID(), version, partner, hotelier, code, status);
    }

    private UUID booked(UUID customer, String withCode) {
        return bookings.create(customer, with(samples.session(9), withCode), key()).id();
    }

    private static CreateBookingRequest with(UUID session, String code) {
        CreateBookingRequest one = people(session, 1);
        return new CreateBookingRequest(session, 1, 0, one.contactName(), one.contactPhone(), one.totalAmount(), one.cancellationPolicy(), null,
                "ar", null, code);
    }

    private static String body(UUID session, String code) {
        return """
                {"scheduleId": "%s", "adults": 1, "children": 0, "contactName": "Amel", "contactPhone": "+216 20 000 000", "totalAmount": 50000,
                 "cancellationPolicy": "FLEXIBLE", "language": "fr", "partnerCode": "%s"}""".formatted(session, code);
    }

    private static String code() {
        return UUID.randomUUID().toString().substring(0, 8).replace('0', 'x').replace('1', 'y');
    }

    private UUID partnerOf(UUID booking) {
        return jdbc.sql("SELECT partner_id FROM booking WHERE id = ?").param(booking).query((row, n) -> row.getObject(1, UUID.class)).list().getFirst();
    }

    private List<String> announced(UUID booking) {
        return jdbc.sql("SELECT payload::json->'payload'->>'partnerId' FROM outbox_event WHERE topic = 'booking.booking.v1' AND aggregate_id = ? ORDER BY sequence")
                .param(booking.toString()).query(String.class).list();
    }

    private static RequestPostProcessor user(UUID id, String role) {
        return jwt().jwt(token -> token.subject(id.toString())).authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }
}
