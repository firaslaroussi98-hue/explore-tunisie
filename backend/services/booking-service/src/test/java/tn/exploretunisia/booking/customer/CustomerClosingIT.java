package tn.exploretunisia.booking.customer;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import tn.exploretunisia.booking.BookingIntegrationTest;
import tn.exploretunisia.booking.BookingSamples;
import tn.exploretunisia.booking.booking.domain.Pickup;
import tn.exploretunisia.booking.booking.application.BookingService;
import tn.exploretunisia.booking.customer.application.CustomerClosing;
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
import static tn.exploretunisia.booking.BookingSamples.PRICE;
import static tn.exploretunisia.booking.BookingSamples.key;
import static tn.exploretunisia.booking.BookingSamples.people;

/** What an account that is closed means for its bookings. */
class CustomerClosingIT extends BookingIntegrationTest {

    @Autowired
    private MockMvc http;
    @Autowired
    private BookingService bookings;
    @Autowired
    private CustomerClosing customers;
    @Autowired
    private BookingSamples samples;
    @Autowired
    private JdbcClient jdbc;
    @Autowired
    private KafkaTemplate<String, String> kafka;

    private final UUID customer = UUID.randomUUID();
    private final RequestPostProcessor checker = user("ACCOUNT_CHECKER");

    @Test
    void whatIsOpenIsCountedAndDoesNotStopAnything() throws Exception {
        UUID session = samples.session(9);
        String look = "/internal/customers/" + customer + "/obligations", close = "/internal/customers/" + customer + "/closing";
        for (String role : List.of("TRAVELER", "PROVIDER", "SUPPORT", "ADMIN", "SUPER_ADMIN", "CONTACT_READER")) {
            http.perform(get(look).with(user(role))).andExpect(status().isForbidden());
            http.perform(post(close).with(user(role))).andExpect(status().isForbidden());
        }
        UUID booking = held(session);
        http.perform(post(close).with(checker)).andExpect(status().isOk()).andExpect(jsonPath("$.waitingForPayment").value(1))
                .andExpect(jsonPath("$.upcomingBookings").value(0)).andExpect(jsonPath("$.refundsStarting").value(0));
        bookings.paymentSucceeded(UUID.randomUUID(), booking, "paid");
        http.perform(post(close).with(checker)).andExpect(jsonPath("$.waitingForPayment").value(0)).andExpect(jsonPath("$.upcomingBookings").value(1));
        bookings.requestCancellation(booking, customer, PRICE, null);
        http.perform(post(close).with(checker)).andExpect(jsonPath("$.upcomingBookings").value(0)).andExpect(jsonPath("$.refundsStarting").value(1));
        held(session);
        jdbc.sql("UPDATE booking_cancellation SET cancelled_at = now() - interval '11 minutes' WHERE booking_id = ?").param(booking).update();
        http.perform(get(look).with(checker)).andExpect(jsonPath("$.refundsStarting").value(0));
        // An outing that is over keeps nobody.
        UUID over = samples.session(2), been = held(over);
        bookings.paymentSucceeded(UUID.randomUUID(), been, "paid");
        samples.sessionEnded(over, 1);
        http.perform(get(look).with(checker)).andExpect(jsonPath("$.upcomingBookings").value(0));
    }

    @Test
    void onceNothingIsOpenNobodyBooksWithThisAccount() {
        UUID session = samples.session(9);
        assertThat(customers.look(customer).isEmpty()).isTrue();
        UUID late = held(session);
        samples.holdEnded(late);
        bookings.expireDueHolds();
        assertThat(customers.stopBooking(customer).isEmpty()).isTrue();
        assertThat(refused(session)).isEqualTo("ACCOUNT_CLOSED");
        // Money that still comes goes back instead of making a booking nobody can see.
        bookings.paymentSucceeded(UUID.randomUUID(), late, "paid");
        assertThat(samples.bookingEvents(late)).endsWith("booking.refund-required.v1");
        assertThat(samples.reserved(session)).isZero();

        // The account was not closed after all.
        jdbc.sql("UPDATE customer_closure SET paused_until = now() - interval '1 second' WHERE customer_id = ?").param(customer).update();
        held(session);
    }

    @Test
    void aBookingAndTheClosingAtTheSameMomentNeverBothSucceed() throws Exception {
        for (int round = 0; round < 10; round++) {
            UUID person = UUID.randomUUID(), session = samples.session(5);
            try (var pool = Executors.newFixedThreadPool(2)) {
                Callable<Boolean> booking = () -> {
                    try {
                        bookings.create(person, people(session, 1), key());
                        return true;
                    } catch (DomainException refused) {
                        return false;
                    }
                };
                Callable<Boolean> closing = () -> customers.stopBooking(person).isEmpty();
                var both = pool.invokeAll(List.of(booking, closing));
                assertThat(both.get(0).get()).isNotEqualTo(both.get(1).get());
            }
        }
    }

    @Test
    void theEventsHideRestoreAndEraseThePerson() throws Exception {
        UUID session = samples.session(9), booking = held(session), given = held(session);
        samples.offersPickup(session, 2, BookingSamples.DOUZ);
        bookings.changePickup(booking, customer, new Pickup("Douz", 30, "Amel, 12 rue du Port"));
        bookings.paymentSucceeded(UUID.randomUUID(), booking, "paid");
        bookings.requestCancellation(given, customer, null, "I am ill");
        samples.sessionEnded(session, 1);
        bookings.markCompleted(booking, samples.providerOf(session));
        assertThat(nameSeenBy(session, booking)).isEqualTo("Amel Test");

        send("closed", 3);
        await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> assertThat(nameSeenBy(session, booking)).isNull());
        assertThat(refused(samples.session(2))).isEqualTo("ACCOUNT_CLOSED");
        send("restored", 4);
        await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> assertThat(nameSeenBy(session, booking)).isEqualTo("Amel Test"));
        customers.closed(UUID.randomUUID(), customer, 3);
        assertThat(nameSeenBy(session, booking)).as("an older event").isEqualTo("Amel Test");
        held(samples.session(2));

        send("erased", 6);
        await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> assertThat(jdbc.sql("""
                        SELECT count(*) FROM booking b LEFT JOIN booking_cancellation c ON c.booking_id = b.id
                          LEFT JOIN booking_status_history h ON h.booking_id = b.id AND h.changed_by = b.customer_id::text
                         WHERE b.customer_id = ? AND coalesce(b.contact_name, b.contact_phone, b.pickup_address, c.reason, h.reason) IS NOT NULL""")
                .param(customer).query(Long.class).single()).isZero());
        assertThat(jdbc.sql("SELECT total_amount FROM booking WHERE id = ?").param(booking).query(Long.class).single()).isEqualTo(PRICE);
        assertThat(jdbc.sql("SELECT count(*) FROM record_history WHERE row_id = ? AND data::text LIKE '%Amel%'").param(booking.toString())
                .query(Long.class).single()).isZero();
    }

    private String nameSeenBy(UUID session, UUID booking) {
        UUID provider = samples.providerOf(session);
        String alone = bookings.getForProvider(booking, provider).contactName();
        assertThat(bookings.listOfSession(session, provider)).filteredOn(one -> one.id().equals(booking)).singleElement()
                .satisfies(one -> assertThat(one.contactName()).isEqualTo(alone));
        return alone;
    }

    private void send(String what, int version) {
        kafka.send("identity.account.v1", customer.toString(), """
                {"eventId":"%s","eventType":"account.%s.v1","schemaVersion":1,"aggregateVersion":%d,"payload":{"userId":"%s"}}"""
                .formatted(UUID.randomUUID(), what, version, customer));
    }

    private UUID held(UUID session) {
        return bookings.create(customer, people(session, 1), key()).id();
    }

    private String refused(UUID session) {
        return catchThrowableOfType(DomainException.class, () -> held(session)).errorCode();
    }

    private static RequestPostProcessor user(String role) {
        return jwt().jwt(token -> token.subject(UUID.randomUUID().toString())).authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }
}
