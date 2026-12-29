package tn.exploretunisia.booking.statistics;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import tn.exploretunisia.booking.BookingIntegrationTest;
import tn.exploretunisia.booking.BookingSamples;
import tn.exploretunisia.booking.booking.adapter.in.web.dto.CreateBookingRequest;
import tn.exploretunisia.booking.booking.application.BookingService;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static tn.exploretunisia.booking.BookingSamples.PRICE;
import static tn.exploretunisia.booking.BookingSamples.key;
import static tn.exploretunisia.booking.BookingSamples.people;

class BookingFiguresIT extends BookingIntegrationTest {

    @Autowired
    private MockMvc http;
    @Autowired
    private BookingService bookings;
    @Autowired
    private BookingSamples samples;
    @Autowired
    private JdbcClient jdbc;

    private final UUID activity = UUID.randomUUID();
    private final UUID provider = UUID.randomUUID();
    private final RequestPostProcessor owner = provider(provider);

    @Test
    void aProviderSeesEachMonthOfTheOutings() throws Exception {
        UUID may = session(10), june = session(4), cancelled = session(6);
        paid(may, 2);
        paid(may, 3);
        UUID gone = paid(may, 1);
        bookings.requestCancellation(gone, customerOf(gone), PRICE, null);
        held(may, 1);
        UUID unpaid = held(may, 1);
        bookings.requestCancellation(unpaid, customerOf(unpaid), null, null);
        bookings.cancelSession(cancelled, provider, "Storm");
        startsAt(may, "2027-05-31T22:59:00Z");
        startsAt(cancelled, "2027-05-12T08:00:00Z");
        // Already June in Tunisia.
        startsAt(june, "2027-05-31T23:00:00Z");
        String page = "/api/v1/provider/bookings/months";
        http.perform(get(page + "?from=2027-05&to=2027-06").with(owner)).andExpect(status().isOk()).andExpect(content().json("""
                {"months": [{"month": "2027-05", "bookings": 2, "participants": 5, "places": 10, "cancellations": 1},
                            {"month": "2027-06", "bookings": 0, "participants": 0, "places": 4, "cancellations": 0}]}"""));
        http.perform(get(page + "?from=2027-05&to=2027-06").with(provider(UUID.randomUUID()))).andExpect(jsonPath("$.months").isEmpty());
        http.perform(get(page + "?from=2027-05&to=2030-06").with(owner)).andExpect(status().isBadRequest());
        http.perform(get(page + "?from=2027-05&to=2027-06").with(user("ADMIN"))).andExpect(status().isForbidden());
    }

    @Test
    void theOverviewSaysWhatComesAndWhatMustBeMarked() throws Exception {
        UUID over = session(5), next = session(5), later = session(5), cancelled = session(5);
        paid(over, 2);
        UUID marked = paid(over, 1);
        samples.sessionEnded(over, 2);
        bookings.markCompleted(marked, provider);
        samples.startsIn(next, Duration.ofHours(-1));
        bookings.cancelSession(cancelled, provider, "Storm");
        http.perform(get("/api/v1/provider/bookings/overview").with(owner)).andExpect(status().isOk())
                .andExpect(jsonPath("$.next.length()").value(2)).andExpect(jsonPath("$.next[0].id").value(next.toString()))
                .andExpect(jsonPath("$.next[1].id").value(later.toString()))
                .andExpect(jsonPath("$.attendance.length()").value(1)).andExpect(jsonPath("$.attendance[0].scheduleId").value(over.toString()))
                .andExpect(jsonPath("$.attendance[0].bookings").value(1)).andExpect(jsonPath("$.attendance[0].activityTitle").value("Kayak"));
        http.perform(get("/api/v1/provider/bookings/overview").with(provider(UUID.randomUUID()))).andExpect(jsonPath("$.next").isEmpty())
                .andExpect(jsonPath("$.attendance").isEmpty());
    }

    @Test
    void supportSeesPaidDatesOfWhatIsSuspended() throws Exception {
        UUID session = session(9), empty = session(9), other = samples.session(9);
        paid(session, 2);
        UUID booking = paid(session, 1);
        held(empty, 1);
        paid(other, 1);
        assertThat(endangered(session)).isNull();
        samples.activity(activity, provider, "SUSPENDED", PRICE, 9);
        assertThat(endangered(session)).contains("\"suspended\":\"ACTIVITY\"", "\"paidBookings\":2", "\"participants\":3", "\"totalAmount\":150000")
                .doesNotContain("Amel", customerOf(booking).toString());
        assertThat(endangered(empty)).as("nobody paid").isNull();
        assertThat(endangered(other)).isNull();
        jdbc.sql("INSERT INTO provider_copy (provider_id, status, version) VALUES (?, 'SUSPENDED', 1)").param(samples.providerOf(other)).update();
        assertThat(endangered(other)).contains("\"suspended\":\"PROVIDER\"");
        UUID trip = UUID.randomUUID(), guide = UUID.randomUUID();
        samples.trip(trip, guide, 1, true);
        UUID nights = samples.session(trip, guide, 5, 20);
        UUID onTrip = bookings.create(UUID.randomUUID(), new CreateBookingRequest(nights, 1, 0, "Amel Test", "+216 20 000 000", PRICE, "TRIP", null, "ar", null, null), key()).id();
        bookings.paymentSucceeded(UUID.randomUUID(), onTrip, "paid");
        assertThat(endangered(nights)).isNull();
        samples.trip(trip, guide, 2, false);
        assertThat(endangered(nights)).contains("\"suspended\":\"LICENCE\"");
        samples.sessionEnded(session, 1);
        assertThat(endangered(session)).as("it is over").isNull();
        for (String role : List.of("TRAVELER", "PROVIDER", "MODERATOR", "FINANCE")) {
            http.perform(get("/api/v1/admin/schedules/suspended").with(user(role))).andExpect(status().isForbidden());
        }
    }

    /** @return its line, or null */
    private String endangered(UUID session) throws Exception {
        String page = http.perform(get("/api/v1/admin/schedules/suspended?size=100").with(user("SUPPORT"))).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return page.contains(session.toString()) ? page.substring(page.indexOf(session.toString()), page.indexOf('}', page.indexOf(session.toString()))) : null;
    }

    private UUID session(int places) {
        samples.activity(activity, provider, "PUBLISHED", PRICE, 1);
        UUID session = samples.session(activity, provider, places);
        // The next one of the same activity needs another start.
        jdbc.sql("UPDATE activity_schedule SET start_at = start_at + make_interval(mins => (random() * 400)::int + 1), end_at = end_at + interval '9 hours' WHERE id = ?")
                .param(session).update();
        return session;
    }

    private void startsAt(UUID session, String start) {
        samples.startsIn(session, Duration.between(Instant.now(), Instant.parse(start)));
        // Exactly, whatever the clock of the database says.
        jdbc.sql("UPDATE activity_schedule SET start_at = ?::timestamptz WHERE id = ?").params(start, session).update();
        jdbc.sql("UPDATE booking SET session_start_at = ?::timestamptz WHERE schedule_id = ?").params(start, session).update();
    }

    private UUID held(UUID session, int people) {
        return bookings.create(UUID.randomUUID(), people(session, people), key()).id();
    }

    private UUID paid(UUID session, int people) {
        UUID booking = held(session, people);
        bookings.paymentSucceeded(UUID.randomUUID(), booking, "paid");
        return booking;
    }

    private UUID customerOf(UUID booking) {
        return jdbc.sql("SELECT customer_id FROM booking WHERE id = ?").param(booking).query(UUID.class).single();
    }

    private static RequestPostProcessor provider(UUID provider) {
        return jwt().jwt(token -> token.subject(UUID.randomUUID().toString()).claim("provider_id", provider.toString()))
                .authorities(new SimpleGrantedAuthority("ROLE_PROVIDER"));
    }

    private static RequestPostProcessor user(String role) {
        return jwt().jwt(token -> token.subject(UUID.randomUUID().toString())).authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }
}
