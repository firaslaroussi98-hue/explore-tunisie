package tn.exploretunisia.booking.booking;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import tn.exploretunisia.booking.BookingIntegrationTest;
import tn.exploretunisia.booking.BookingSamples;
import tn.exploretunisia.booking.booking.application.BookingService;

import java.time.LocalDate;
import java.util.UUID;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static tn.exploretunisia.booking.BookingSamples.PRICE;
import static tn.exploretunisia.booking.BookingSamples.inDays;
import static tn.exploretunisia.booking.BookingSamples.key;
import static tn.exploretunisia.booking.BookingSamples.people;

class BookingHttpIT extends BookingIntegrationTest {

    @Autowired
    private MockMvc http;
    @Autowired
    private BookingService bookings;
    @Autowired
    private BookingSamples samples;

    private final UUID customer = UUID.randomUUID();

    @Test
    void aTravelerBooksOnceAndSeesTheBooking() throws Exception {
        UUID session = samples.session(5);
        String key = key();
        for (int i = 0; i < 2; i++) {
            http.perform(booking(session, 2, 1, "+216 20 000 000", 3 * PRICE).header("Idempotency-Key", key).with(traveler(customer)))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.status").value("PENDING_PAYMENT"))
                    .andExpect(jsonPath("$.totalAmount").value(3 * PRICE));
        }
        http.perform(get("/api/v1/me/bookings").with(traveler(customer))).andExpect(jsonPath("$.items.length()").value(1));
    }

    @Test
    void theRulesForCancellingAreReadFromTheSettingsWithoutAnAccount() throws Exception {
        http.perform(get("/api/v1/cancellation-policies")).andExpect(status().isOk()).andExpect(content().json("""
                [{"policy": "FLEXIBLE", "steps": [{"hours": 24, "percent": 100}]},
                 {"policy": "MODERATE", "steps": [{"hours": 72, "percent": 100}, {"hours": 24, "percent": 50}]},
                 {"policy": "STRICT", "steps": [{"hours": 168, "percent": 50}]},
                 {"policy": "TRIP", "steps": [{"hours": 720, "percent": 100}, {"hours": 336, "percent": 50}]}]""", JsonCompareMode.STRICT));
    }

    @Test
    void onlyTheTravelerChoosesWhereToBeFetched() throws Exception {
        UUID session = samples.session(5);
        samples.offersPickup(session, 2, BookingSamples.DOUZ);
        String path = "/api/v1/bookings/" + bookings.create(customer, people(session, 1), key()).id() + "/pickup";
        String body = """
                {"place": "Douz", "minutesBefore": 30, "address": "Hotel Amel 12"}""";
        http.perform(put(path).contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isUnauthorized());
        http.perform(put(path).contentType(MediaType.APPLICATION_JSON).content(body).with(traveler(UUID.randomUUID()))).andExpect(status().isNotFound());
        http.perform(put(path).contentType(MediaType.APPLICATION_JSON).content(body.replace("Hotel Amel 12", " ")).with(traveler(customer)))
                .andExpect(status().isBadRequest());
        http.perform(put(path).contentType(MediaType.APPLICATION_JSON).content(body).with(traveler(customer)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.pickup.address").value("Hotel Amel 12"));
        http.perform(delete(path).with(traveler(UUID.randomUUID()))).andExpect(status().isNotFound());
        http.perform(delete(path).with(traveler(customer))).andExpect(status().isOk()).andExpect(jsonPath("$.pickup").doesNotExist());
    }

    @Test
    void aBookingShowsItsOwnRule() throws Exception {
        UUID id = bookings.create(customer, people(samples.session(5), 1), key()).id();
        http.perform(get("/api/v1/bookings/" + id).with(traveler(customer)))
                .andExpect(jsonPath("$.cancellationSteps[0].hours").isNumber()).andExpect(jsonPath("$.cancellationSteps[0].percent").isNumber());
    }

    @Test
    void aBookingNeedsAnIdempotencyKeyAndAnAccount() throws Exception {
        UUID session = samples.session(5);
        http.perform(booking(session, 1, 0, "20000000", PRICE).with(traveler(customer))).andExpect(status().isBadRequest());
        http.perform(booking(session, 1, 0, "20000000", PRICE).with(traveler(customer)).header("Idempotency-Key", " "))
                .andExpect(status().isBadRequest());
        http.perform(booking(session, 1, 0, "20000000", PRICE).header("Idempotency-Key", key())).andExpect(status().isUnauthorized());
    }

    @ParameterizedTest
    @CsvSource({"0, 1, 20000000, 50000", "-1, 2, 20000000, 50000", "1, -1, 20000000, 50000", "1, 0, call me, 50000",
            "1, 0, 20000000, 0", "101, 0, 20000000, 50000"})
    void impossibleBookingsAreRefused(int adults, int children, String phone, long total) throws Exception {
        http.perform(booking(UUID.randomUUID(), adults, children, phone, total).header("Idempotency-Key", key()).with(traveler(customer)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void anotherPriceComesWithTheNewTotal() throws Exception {
        http.perform(booking(samples.session(5), 2, 0, "20000000", 90_000).header("Idempotency-Key", key()).with(traveler(customer)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("PRICE_CHANGED"))
                .andExpect(jsonPath("$.totalAmount").value(2 * PRICE))
                .andExpect(jsonPath("$.totalCurrency").value("TND"));
    }

    @Test
    void someoneElsesBookingDoesNotExist() throws Exception {
        UUID session = samples.session(5);
        UUID id = bookings.create(customer, people(session, 1), key()).id();
        http.perform(get("/api/v1/bookings/" + id).with(traveler(UUID.randomUUID()))).andExpect(status().isNotFound());
        http.perform(post("/api/v1/bookings/" + id + "/cancellation-requests").with(traveler(UUID.randomUUID())))
                .andExpect(status().isNotFound());
        http.perform(get("/api/v1/provider/bookings/" + id).with(provider(UUID.randomUUID()))).andExpect(status().isNotFound());
        http.perform(post("/api/v1/provider/bookings/" + id + "/no-show").with(provider(UUID.randomUUID()))).andExpect(status().isNotFound());
        http.perform(get("/api/v1/provider/schedules/" + session + "/bookings").with(provider(UUID.randomUUID())))
                .andExpect(status().isNotFound());
    }

    @Test
    void theProviderSeesTheContactOnlyOnceItIsPaid() throws Exception {
        UUID session = samples.session(5), owner = samples.providerOf(session);
        UUID id = bookings.create(customer, people(session, 1), key()).id();
        String page = "/api/v1/provider/bookings/" + id;
        http.perform(get(page).with(provider(owner))).andExpect(status().isOk()).andExpect(jsonPath("$.contactPhone").doesNotExist())
                .andExpect(jsonPath("$.contactName").doesNotExist());
        bookings.paymentSucceeded(UUID.randomUUID(), id, "paid");
        http.perform(get(page).with(provider(owner))).andExpect(jsonPath("$.contactPhone").value("+216 20 000 000"));
        http.perform(get("/api/v1/provider/schedules/" + session + "/bookings").with(provider(owner)))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].contactName").value("Amel Test"));
    }

    @Test
    void sessionsBelongToProviders() throws Exception {
        UUID session = samples.session(5), owner = samples.providerOf(session), activity = samples.activityOf(session);
        String sessions = "/api/v1/provider/activities/" + activity + "/schedules";
        String body = """
                {"startAt": "%s", "capacity": 6, "repeatWeeks": 1}""".formatted(inDays(4));
        http.perform(json(post(sessions), body).with(traveler(customer))).andExpect(status().isForbidden());
        http.perform(json(post(sessions), body).with(provider(owner))).andExpect(status().isCreated())
                .andExpect(jsonPath("$.length()").value(2));
        http.perform(json(post(sessions), "{\"startAt\": \"2030-01-01T10:00\", \"capacity\": 0}").with(provider(owner)))
                .andExpect(status().isBadRequest());
        http.perform(json(put("/api/v1/provider/schedules/" + session + "/capacity"), "{\"capacity\": 7}").with(provider(owner)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.capacity").value(7));
        LocalDate today = LocalDate.now();
        http.perform(get("/api/v1/provider/schedules?from={a}&to={b}", today, today.plusDays(30)).with(provider(owner)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(2 + 1));
        http.perform(get("/api/v1/provider/schedules?from={a}&to={b}", today, today.plusDays(63)).with(provider(owner)))
                .andExpect(status().isBadRequest());
        http.perform(get("/api/v1/provider/schedules?from={a}&to={b}", "+999999999-12-31", "+999999999-12-31").with(provider(owner)))
                .andExpect(status().isBadRequest());
        http.perform(get("/api/v1/activities/" + activity + "/schedules/" + session)).andExpect(status().isOk());
        http.perform(get("/api/v1/activities/" + activity + "/schedules?from=+999999999-12-31")).andExpect(status().isBadRequest());
        http.perform(get("/api/v1/activities/" + activity + "/schedules")).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3)).andExpect(jsonPath("$[0].providerId").doesNotExist());
    }

    @Test
    void aPaidBookingIsCancelledWithTheRefundThatWasShown() throws Exception {
        UUID id = bookings.create(customer, people(samples.session(5), 2), key()).id();
        bookings.paymentSucceeded(UUID.randomUUID(), id, "paid");
        String page = "/api/v1/bookings/" + id;
        http.perform(get(page).with(traveler(customer))).andExpect(jsonPath("$.refundIfCancelled").value(2 * PRICE))
                .andExpect(jsonPath("$.refundFallsAt").exists()).andExpect(jsonPath("$.cancelledBy").doesNotExist());
        http.perform(post(page + "/cancellation-requests").with(traveler(customer))).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("REFUND_CHANGED")).andExpect(jsonPath("$.refundAmount").value(2 * PRICE));
        http.perform(json(post(page + "/cancellation-requests"), "{\"refundAmount\": 100000}").with(traveler(customer)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.refundAmount").value(2 * PRICE)).andExpect(jsonPath("$.cancelledBy").value("TRAVELER"));
    }

    @Test
    void supportFindsAndCancelsABookingWithoutSeeingWhoMadeIt() throws Exception {
        UUID session = samples.session(5), staff = UUID.randomUUID();
        UUID id = bookings.create(customer, people(session, 1), key()).id();
        bookings.paymentSucceeded(UUID.randomUUID(), id, "paid");
        String page = "/api/v1/admin/bookings/" + id;
        String full = "{\"refund\": \"FULL\", \"refundAmount\": 50000, \"reason\": \"The provider did not come\"}";
        for (String role : new String[]{"TRAVELER", "PROVIDER", "MODERATOR", "FINANCE"}) {
            http.perform(get(page).with(user(staff, role))).andExpect(status().isForbidden());
            http.perform(json(post(page + "/cancellation"), full).with(user(staff, role))).andExpect(status().isForbidden());
            http.perform(json(post("/api/v1/admin/schedules/" + session + "/cancellation"), "{\"reason\": \"x\"}").with(user(staff, role)))
                    .andExpect(status().isForbidden());
        }
        http.perform(get(page).with(user(staff, "SUPPORT"))).andExpect(status().isOk())
                .andExpect(jsonPath("$.refundByRule").value(PRICE)).andExpect(jsonPath("$.sessionPaidBookings").value(1))
                .andExpect(content().string(not(containsString("Amel")))).andExpect(content().string(not(containsString("+216"))))
                .andExpect(content().string(not(containsString(customer.toString()))));
        http.perform(json(post(page + "/cancellation"), "{\"refund\": \"FULL\", \"refundAmount\": 50000, \"reason\": \" \"}").with(user(staff, "SUPPORT")))
                .andExpect(status().isBadRequest());
        http.perform(json(post(page + "/cancellation"), full).with(user(customer, "SUPPORT"))).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("OWN_BOOKING"));
        http.perform(json(post(page + "/cancellation"), full).with(user(staff, "SUPPORT"))).andExpect(status().isOk())
                .andExpect(jsonPath("$.cancelledBy").value("SUPPORT")).andExpect(jsonPath("$.refundAmount").value(PRICE));
        http.perform(get("/api/v1/bookings/" + id).with(traveler(customer))).andExpect(jsonPath("$.cancelledBy").value("SUPPORT"))
                .andExpect(jsonPath("$.cancellationReason").doesNotExist());
        http.perform(get("/api/v1/admin/bookings/" + UUID.randomUUID()).with(user(staff, "SUPPORT"))).andExpect(status().isNotFound());
    }

    @Test
    void aProviderGivesAReasonToCancelADate() throws Exception {
        UUID session = samples.session(5), owner = samples.providerOf(session);
        String path = "/api/v1/provider/schedules/" + session + "/cancellation";
        http.perform(post(path).with(provider(owner))).andExpect(status().isBadRequest());
        http.perform(json(post(path), "{\"reason\": \"  \"}").with(provider(owner))).andExpect(status().isBadRequest());
        http.perform(json(post(path), "{\"reason\": \"Storm\"}").with(provider(UUID.randomUUID()))).andExpect(status().isNotFound());
        http.perform(json(post(path), "{\"reason\": \"Storm\"}").with(provider(owner))).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));
    }

    private static MockHttpServletRequestBuilder booking(UUID session, int adults, int children, String phone, long total) {
        return json(post("/api/v1/bookings"), """
                {"scheduleId": "%s", "adults": %d, "children": %d, "contactName": "Amel Test", "contactPhone": "%s", "totalAmount": %d, "cancellationPolicy": "FLEXIBLE"}"""
                .formatted(session, adults, children, phone, total));
    }

    private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, String body) {
        return request.contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private static RequestPostProcessor traveler(UUID user) {
        return user(user, "TRAVELER");
    }

    private static RequestPostProcessor user(UUID user, String role) {
        return jwt().jwt(token -> token.subject(user.toString())).authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }

    private static RequestPostProcessor provider(UUID provider) {
        return jwt().jwt(token -> token.subject(UUID.randomUUID().toString()).claim("provider_id", provider.toString()))
                .authorities(new SimpleGrantedAuthority("ROLE_PROVIDER"));
    }
}
