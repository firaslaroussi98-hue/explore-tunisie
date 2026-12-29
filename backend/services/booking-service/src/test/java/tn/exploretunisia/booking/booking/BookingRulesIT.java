package tn.exploretunisia.booking.booking;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.kafka.core.KafkaTemplate;
import tn.exploretunisia.booking.BookingIntegrationTest;
import tn.exploretunisia.booking.BookingSamples;
import tn.exploretunisia.booking.activity.application.ActivityDirectory;
import tn.exploretunisia.booking.activity.domain.PickupPlace;
import tn.exploretunisia.booking.booking.adapter.out.persistence.BookingRepository;
import tn.exploretunisia.booking.booking.adapter.in.web.dto.CreateBookingRequest;
import tn.exploretunisia.booking.booking.adapter.in.web.dto.PickupRequest;
import tn.exploretunisia.booking.booking.adapter.in.web.dto.ProviderBookingResponse;
import tn.exploretunisia.booking.booking.application.BookingService;
import tn.exploretunisia.booking.booking.domain.BookingStatus;
import tn.exploretunisia.booking.booking.domain.Pickup;
import tn.exploretunisia.booking.schedule.adapter.in.web.dto.CreateScheduleRequest;
import tn.exploretunisia.booking.schedule.application.ScheduleService;
import tn.exploretunisia.commons.error.DomainException;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.awaitility.Awaitility.await;
import static tn.exploretunisia.booking.BookingSamples.PRICE;
import static tn.exploretunisia.booking.BookingSamples.key;
import static tn.exploretunisia.booking.BookingSamples.people;

class BookingRulesIT extends BookingIntegrationTest {

    @Autowired
    private BookingService bookings;
    @Autowired
    private ScheduleService sessions;
    @Autowired
    private ActivityDirectory directory;
    @Autowired
    private BookingSamples samples;
    @Autowired
    private KafkaTemplate<String, String> kafka;
    @Autowired
    private JdbcClient jdbc;

    private final UUID customer = UUID.randomUUID();

    @Test
    void aBookingKeepsWhatTheTravelerAgreedTo() {
        UUID session = samples.session(5);
        var made = bookings.create(customer, new CreateBookingRequest(session, 2, 1, " Amel Test ", "+216 20 000 000", 3 * PRICE, "FLEXIBLE", null, "ar", null, null), key());
        samples.activity(samples.activityOf(session), samples.providerOf(session), "PUBLISHED", 99_000, 2);

        var booking = bookings.getForCustomer(made.id(), customer);
        assertThat(booking.status()).isEqualTo(BookingStatus.PENDING_PAYMENT);
        assertThat(booking.totalAmount()).isEqualTo(150_000);
        assertThat(booking.unitPriceAmount()).isEqualTo(PRICE);
        assertThat(booking.participantsCount()).isEqualTo(3);
        assertThat(booking.contactName()).isEqualTo("Amel Test");
        assertThat(booking.cancellationPolicy()).isEqualTo("FLEXIBLE");
        assertThat(Duration.between(booking.createdAt(), booking.holdExpiresAt())).isEqualTo(Duration.ofMinutes(15));
        assertThat(samples.reserved(session)).isEqualTo(3);
        var event = samples.events("booking.booking.v1", made.id()).getFirst();
        assertThat(event.toString()).as("no name or phone in events").doesNotContain("Amel").doesNotContain("+216");
    }

    @Test
    void anotherPriceThanTheTravelerSawIsRefusedWithTheNewOne() {
        UUID session = samples.session(5);
        samples.activity(samples.activityOf(session), samples.providerOf(session), "PUBLISHED", 60_000, 2);
        DomainException refused = refused(() -> bookings.create(customer, people(session, 2), key()));
        assertThat(refused.errorCode()).isEqualTo("PRICE_CHANGED");
        assertThat(refused.facts()).isEqualTo(Map.of("totalAmount", 120_000L, "totalCurrency", "TND"));
        assertThat(samples.reserved(session)).isZero();
    }

    @Test
    void whatIsNotPublicCannotBeBooked() {
        UUID session = samples.session(5), activity = samples.activityOf(session), provider = samples.providerOf(session);
        for (String status : new String[]{"SUSPENDED", "ARCHIVED"}) {
            samples.activity(activity, provider, status, PRICE, 2);
            assertThat(code(() -> bookings.create(customer, people(session, 1), key()))).isEqualTo("ACTIVITY_NOT_AVAILABLE");
            assertThat(sessions.listBookable(activity, null)).isEmpty();
        }
        samples.activity(activity, provider, "PUBLISHED", PRICE, 1);
        assertThat(sessions.listBookable(activity, null)).as("an older event changes nothing").isEmpty();
        samples.activity(activity, provider, "PUBLISHED", PRICE, 3);
        assertThat(sessions.listBookable(activity, null)).hasSize(1);

        directory.providerChanged(UUID.randomUUID(), 5, provider, "SUSPENDED", false);
        assertThat(code(() -> bookings.create(customer, people(session, 1), key()))).isEqualTo("ACTIVITY_NOT_AVAILABLE");
        assertThat(sessions.listBookable(activity, null)).isEmpty();
    }

    @Test
    void suspensionsArriveThroughKafka() {
        UUID session = samples.session(5), activity = samples.activityOf(session), provider = samples.providerOf(session);
        kafka.send("identity.provider.v1", provider.toString(), """
                {"eventId":"%s","eventType":"provider.suspended.v1","schemaVersion":1,"aggregateVersion":4,
                 "payload":{"providerId":"%s","userId":"%s","businessName":"X","status":"SUSPENDED"}}
                """.formatted(UUID.randomUUID(), provider, UUID.randomUUID()));
        await().atMost(Duration.ofSeconds(30)).until(() -> sessions.listBookable(activity, null).isEmpty());
    }

    @Test
    void bookingEndsTwelveHoursBeforeTheStart() {
        UUID session = samples.session(5);
        jdbc.sql("UPDATE activity_schedule SET booking_closes_at = now() - interval '1 second' WHERE id = ?").param(session).update();
        assertThat(code(() -> bookings.create(customer, people(session, 1), key()))).isEqualTo("SESSION_CLOSED");
        assertThat(sessions.listBookable(samples.activityOf(session), null)).isEmpty();
    }

    @Test
    void onePersonCannotHoldEveryPlaceWithoutPaying() {
        UUID session = samples.session(10);
        UUID first = bookings.create(customer, people(session, 1), key()).id();
        bookings.create(customer, people(session, 1), key());
        bookings.create(customer, people(session, 1), key());
        assertThat(code(() -> bookings.create(customer, people(session, 1), key()))).isEqualTo("TOO_MANY_UNPAID_BOOKINGS");
        bookings.requestCancellation(first, customer, null, null);
        bookings.create(customer, people(session, 1), key());
        assertThat(samples.reserved(session)).isEqualTo(3);
    }

    /** Otherwise one account could keep a session empty for weeks, fifteen minutes at a time. */
    @Test
    void afterThreeUnpaidBookingsInADayAPersonHasToWait() {
        UUID session = samples.session(10);
        expired(session, 1);
        // Giving up just before the end blocks others as long as letting it run out.
        UUID late = bookings.create(customer, people(session, 1), key()).id();
        jdbc.sql("UPDATE booking SET created_at = created_at - interval '14 minutes' WHERE id = ?").param(late).update();
        bookings.requestCancellation(late, customer, null, BookingRepository.LATE_PAYMENT + "a trick"); // a reason proves nothing
        // A quick change of mind costs nobody anything.
        for (int i = 0; i < 4; i++) {
            bookings.requestCancellation(bookings.create(customer, people(session, 1), key()).id(), customer, null, null);
        }
        UUID third = expired(session, 1);

        assertThatThrownBy(() -> bookings.create(customer, people(session, 1), key())).isInstanceOfSatisfying(DomainException.class, refused -> {
            assertThat(refused.errorCode()).isEqualTo("BOOKING_PAUSED");
            assertThat(Instant.parse((String) refused.facts().get("availableAt")))
                    .isBetween(Instant.now().plus(Duration.ofHours(23)), Instant.now().plus(Duration.ofHours(24)));
        });
        bookings.create(UUID.randomUUID(), people(session, 1), key());

        // Paid after all: not somebody who only blocks places.
        jdbc.sql("UPDATE booking SET status = 'CONFIRMED' WHERE id = ?").param(third).update();
        bookings.create(customer, people(session, 1), key());
        jdbc.sql("UPDATE booking SET status = 'EXPIRED' WHERE id = ?").param(third).update();
        assertThat(code(() -> bookings.create(customer, people(session, 1), key()))).isEqualTo("BOOKING_PAUSED");
        jdbc.sql("UPDATE booking_status_history SET changed_at = changed_at - interval '25 hours' WHERE booking_id = ?").param(late).update();
        bookings.create(customer, people(session, 1), key());
    }

    @Test
    void whoPaidLateDidNotBlockPlaces() {
        UUID session = samples.session(10), full = samples.session(1);
        // The money came when somebody else had the place, and goes back.
        UUID refunded = expired(full, 1);
        bookings.create(UUID.randomUUID(), people(full, 1), key());
        bookings.paymentSucceeded(UUID.randomUUID(), refunded, "paid");
        // Confirmed by a late payment, cancelled much later.
        UUID cancelled = expired(session, 1);
        bookings.paymentSucceeded(UUID.randomUUID(), cancelled, "paid");
        jdbc.sql("UPDATE booking SET status = 'CANCELLED' WHERE id = ?").param(cancelled).update();
        expired(session, 1);
        UUID failed = expired(session, 1);
        bookings.paymentFailed(UUID.randomUUID(), failed, "refused by the bank");

        bookings.create(customer, people(session, 1), key());
        expired(session, 1);
        assertThat(code(() -> bookings.create(customer, people(session, 1), key()))).isEqualTo("BOOKING_PAUSED");
    }

    @Test
    void aFailedPaymentKeepsThePlacesAndASecondAttemptConfirms() {
        UUID session = samples.session(5);
        UUID booking = bookings.create(customer, people(session, 2), key()).id();
        bookings.paymentFailed(UUID.randomUUID(), booking, "refused by the bank");
        assertThat(bookings.getForCustomer(booking, customer).status()).isEqualTo(BookingStatus.PENDING_PAYMENT);
        assertThat(samples.reserved(session)).isEqualTo(2);

        UUID event = UUID.randomUUID();
        bookings.paymentSucceeded(event, booking, "paid");
        bookings.paymentSucceeded(event, booking, "paid");
        assertThat(bookings.getForCustomer(booking, customer).status()).isEqualTo(BookingStatus.CONFIRMED);
        assertThat(samples.bookingEvents(booking)).containsExactly("booking.created.v1", "booking.confirmed.v1");
    }

    @Test
    void aLatePaymentTakesThePlacesAgainWhenTheyAreFree() {
        UUID session = samples.session(2), booking = expired(session, 2);
        assertThat(samples.reserved(session)).isZero();
        bookings.paymentSucceeded(UUID.randomUUID(), booking, "paid");
        assertThat(bookings.getForCustomer(booking, customer).status()).isEqualTo(BookingStatus.CONFIRMED);
        assertThat(samples.reserved(session)).isEqualTo(2);
        assertThat(samples.bookingEvents(booking)).doesNotContain("booking.refund-required.v1");
    }

    @Test
    void aLatePaymentIsGivenBackWhenThePlacesAreGone() {
        UUID session = samples.session(2), booking = expired(session, 2);
        bookings.create(UUID.randomUUID(), people(session, 1), key());
        UUID event = UUID.randomUUID();
        bookings.paymentSucceeded(event, booking, "paid");
        bookings.paymentSucceeded(event, booking, "paid");
        assertThat(bookings.getForCustomer(booking, customer).status()).isEqualTo(BookingStatus.EXPIRED);
        assertThat(samples.reserved(session)).isEqualTo(1);
        assertThat(samples.bookingEvents(booking))
                .containsExactly("booking.created.v1", "booking.expired.v1", "booking.refund-required.v1");
    }

    @Test
    void aPaymentForACancelledBookingIsGivenBack() {
        UUID session = samples.session(2);
        UUID booking = bookings.create(customer, people(session, 1), key()).id();
        bookings.requestCancellation(booking, customer, null, "changed plans");
        bookings.requestCancellation(booking, customer, null, "pressed twice");
        bookings.paymentSucceeded(UUID.randomUUID(), booking, "paid");
        assertThat(samples.bookingEvents(booking))
                .containsExactly("booking.created.v1", "booking.cancelled.v1", "booking.refund-required.v1");
        assertThat(samples.reserved(session)).isZero();
    }

    @Test
    void theProviderSaysHowItWentOnlyAfterTheEnd() {
        UUID session = samples.session(5), provider = samples.providerOf(session);
        UUID came = confirmed(session), missed = confirmed(session), unpaid = bookings.create(customer, people(session, 1), key()).id();
        assertThat(code(() -> bookings.markCompleted(came, provider))).isEqualTo("SESSION_NOT_ENDED");
        samples.sessionEnded(session, 1);
        assertThat(bookings.markCompleted(came, provider).status()).isEqualTo(BookingStatus.COMPLETED);
        assertThat(bookings.markCompleted(came, provider).status()).as("pressed twice").isEqualTo(BookingStatus.COMPLETED);
        assertThat(bookings.markNoShow(missed, provider).status()).isEqualTo(BookingStatus.NO_SHOW);
        assertThat(code(() -> bookings.markNoShow(came, provider))).isEqualTo("BOOKING_INVALID_STATE");
        assertThat(code(() -> bookings.markCompleted(unpaid, provider))).isEqualTo("BOOKING_INVALID_STATE");
        assertThat(samples.bookingEvents(came)).endsWith("booking.completed.v1").hasSize(3);
    }

    @Test
    void aDayAfterTheEndABookingCompletesItself() {
        UUID recent = samples.session(5), old = samples.session(5);
        UUID waiting = confirmed(recent), done = confirmed(old);
        samples.sessionEnded(recent, 23);
        samples.sessionEnded(old, 25);
        bookings.completeEndedBookings();
        assertThat(bookings.getForCustomer(waiting, customer).status()).isEqualTo(BookingStatus.CONFIRMED);
        assertThat(bookings.getForCustomer(done, customer).status()).isEqualTo(BookingStatus.COMPLETED);
    }

    @Test
    void theProviderSeesWhoComesOnlyOnceItIsPaid() {
        UUID session = samples.session(5), provider = samples.providerOf(session);
        UUID booking = bookings.create(customer, people(session, 1), key()).id();
        assertThat(bookings.listOfSession(session, provider)).extracting(ProviderBookingResponse::contactPhone).containsOnlyNulls();
        assertThat(bookings.getForProvider(booking, provider).contactName()).isNull();
        bookings.paymentSucceeded(UUID.randomUUID(), booking, "paid");
        assertThat(bookings.getForProvider(booking, provider).contactName()).isEqualTo("Amel Test");
        assertThat(bookings.listOfSession(session, provider).getFirst().contactPhone()).isEqualTo("+216 20 000 000");
    }

    @Test
    void aTripIsBookedInTimeAndOnlyWhileItsProviderIsLicensed() {
        UUID activity = UUID.randomUUID(), provider = UUID.randomUUID();
        samples.trip(activity, provider, 1, false);
        assertThat(code(() -> sessions.create(provider, activity, starting(20)))).isEqualTo("ACTIVITY_NOT_AVAILABLE");
        samples.trip(activity, provider, 2, true);
        assertThatThrownBy(() -> sessions.create(provider, activity, starting(9))).as("ten days to prepare").isInstanceOf(DomainException.class);
        var session = sessions.create(provider, activity, starting(20)).getFirst();
        assertThat(Duration.between(session.bookingClosesAt(), session.startAt())).isEqualTo(Duration.ofDays(10));
        assertThat(Duration.between(session.startAt(), session.endAt())).isEqualTo(Duration.ofHours(57));

        var request = new CreateBookingRequest(session.id(), 1, 0, "Amel Test", "+216 20 000 000", PRICE, "TRIP", null, "ar", null, null);
        UUID booking = bookings.create(customer, request, key()).id();
        bookings.paymentSucceeded(UUID.randomUUID(), booking, "paid");
        assertThat(bookings.getForCustomer(booking, customer).refundIfCancelled()).as("twenty days before: a half").isEqualTo(PRICE / 2);
        directory.providerChanged(UUID.randomUUID(), 3, provider, "ACTIVE", false);
        assertThat(sessions.listBookable(activity, null)).isEmpty();
        assertThat(code(() -> bookings.create(customer, request, key()))).isEqualTo("ACTIVITY_NOT_AVAILABLE");
        assertThat(bookings.getForCustomer(booking, customer).status()).isEqualTo(BookingStatus.CONFIRMED);
    }

    @Test
    void aDateWhoseLengthNoLongerFitsTheNightsIsNotSold() {
        UUID activity = UUID.randomUUID(), provider = UUID.randomUUID();
        samples.trip(activity, provider, 1, true);
        UUID session = samples.session(activity, provider, 5, 20);
        var request = new CreateBookingRequest(session, 1, 0, "Amel Test", "+216 20 000 000", PRICE, "TRIP", null, "ar", null, null);
        UUID late = bookings.create(customer, request, key()).id();
        samples.holdEnded(late);
        bookings.expireDueHolds();
        assertThat(sessions.get(provider, session).activityAvailable()).isTrue();

        samples.activity(activity, provider, "PUBLISHED", PRICE, 2, 10, "TRIP");
        assertThat(sessions.listBookable(activity, null)).as("57 hours, sold as an outing of one day").isEmpty();
        assertThat(code(() -> sessions.getBookable(activity, session))).isEqualTo("SCHEDULE_NOT_FOUND");
        assertThat(code(() -> bookings.create(customer, request, key()))).isEqualTo("ACTIVITY_NOT_AVAILABLE");
        assertThat(sessions.get(provider, session).activityAvailable()).isFalse();
        bookings.paymentSucceeded(UUID.randomUUID(), late, "paid");
        assertThat(samples.reserved(session)).as("paid too late for a date that nobody can book").isZero();

        UUID oneDay = samples.session(activity, provider, 5);
        samples.trip(activity, provider, 3, true);
        assertThat(sessions.listBookable(activity, null)).extracting(one -> one.id()).as("two hours, sold with two nights").containsExactly(session);
        assertThat(sessions.get(provider, oneDay).activityAvailable()).isFalse();
    }

    @Test
    void aTravelerIsFetchedWhereTheProviderOffersItAndOnlyTheProviderReadsTheAddressOncePaid() {
        UUID session = samples.session(5), provider = samples.providerOf(session);
        assertThat(code(() -> bookings.create(customer, fetched(session, "Douz", 30), key()))).as("not offered").isEqualTo("PICKUP_CHANGED");
        samples.offersPickup(session, 2, BookingSamples.DOUZ, new PickupPlace("Tozeur", 150));
        assertThat(code(() -> bookings.create(customer, fetched(session, "Douz", 45), key()))).as("another time").isEqualTo("PICKUP_CHANGED");
        assertThat(samples.reserved(session)).isZero();

        String key = key();
        var made = bookings.create(customer, fetched(session, "Douz", 30), key);
        assertThat(made.pickup().address()).isEqualTo("Hotel Amel 12");
        assertThat(Duration.between(made.pickup().at(), made.sessionStartAt())).isEqualTo(Duration.ofMinutes(30));
        assertThat(bookings.create(customer, fetched(session, "Douz", 30), key).id()).isEqualTo(made.id());
        assertThat(code(() -> bookings.create(customer, people(session, 1), key))).isEqualTo("IDEMPOTENCY_KEY_REUSED");
        assertThat(bookings.getForProvider(made.id(), provider).pickup()).as("not paid").isNull();
        bookings.paymentSucceeded(UUID.randomUUID(), made.id(), "paid");
        assertThat(bookings.getForProvider(made.id(), provider).pickup().address()).isEqualTo("Hotel Amel 12");

        assertThat(code(() -> bookings.changePickup(made.id(), UUID.randomUUID(), null))).isEqualTo("BOOKING_NOT_FOUND");
        assertThat(code(() -> bookings.changePickup(made.id(), customer, new Pickup("Gabes", 30, "x")))).isEqualTo("PICKUP_CHANGED");
        assertThat(bookings.changePickup(made.id(), customer, new Pickup("Tozeur", 150, "Hotel Amel 13")).pickup().place()).isEqualTo("Tozeur");
        assertThat(samples.events("booking.booking.v1", made.id()).toString()).doesNotContain("Hotel");
        assertThat(jdbc.sql("SELECT count(*) FROM record_history WHERE data::text LIKE '%Hotel Amel%'").query(Long.class).single()).isZero();

        assertThat(bookings.getForCustomer(made.id(), customer).pickupOpenUntil()).isBefore(made.sessionStartAt());
        assertThat(bookings.getForCustomer(made.id(), customer).pickupPlaces()).as("also once the activity left the site")
                .containsExactly(BookingSamples.DOUZ, new PickupPlace("Tozeur", 150));
        jdbc.sql("UPDATE activity_schedule SET booking_closes_at = now() - interval '1 second' WHERE id = ?").param(session).update();
        assertThat(code(() -> bookings.changePickup(made.id(), customer, null))).isEqualTo("PICKUP_CLOSED");
        assertThat(bookings.getForCustomer(made.id(), customer).pickupOpenUntil()).isNull();
        assertThat(bookings.getForCustomer(made.id(), customer).pickup().place()).isEqualTo("Tozeur");
    }

    private static CreateBookingRequest fetched(UUID session, String place, int minutesBefore) {
        return new CreateBookingRequest(session, 1, 0, "Amel Test", "+216 20 000 000", PRICE, "FLEXIBLE", null, "ar",
                new PickupRequest(place, minutesBefore, " Hotel Amel 12 "), null);
    }

    private static CreateScheduleRequest starting(int days) {
        return new CreateScheduleRequest(BookingSamples.inDays(days), 5, null, 0);
    }

    @Test
    void someoneElsesBookingDoesNotExist() {
        UUID session = samples.session(5), stranger = UUID.randomUUID();
        UUID booking = confirmed(session);
        samples.sessionEnded(session, 1);
        assertThat(code(() -> bookings.getForCustomer(booking, stranger))).isEqualTo("BOOKING_NOT_FOUND");
        assertThat(code(() -> bookings.requestCancellation(booking, stranger, null, null))).isEqualTo("BOOKING_NOT_FOUND");
        assertThat(code(() -> bookings.getForProvider(booking, stranger))).isEqualTo("BOOKING_NOT_FOUND");
        assertThat(code(() -> bookings.markCompleted(booking, stranger))).isEqualTo("BOOKING_NOT_FOUND");
        assertThat(code(() -> bookings.markNoShow(booking, stranger))).isEqualTo("BOOKING_NOT_FOUND");
        assertThat(code(() -> bookings.listOfSession(session, stranger))).isEqualTo("SCHEDULE_NOT_FOUND");
        assertThat(code(() -> bookings.cancelSession(session, stranger, "storm"))).isEqualTo("SCHEDULE_NOT_FOUND");
    }

    private UUID confirmed(UUID session) {
        UUID booking = bookings.create(customer, people(session, 1), key()).id();
        bookings.paymentSucceeded(UUID.randomUUID(), booking, "paid");
        return booking;
    }

    private UUID expired(UUID session, int people) {
        UUID booking = bookings.create(customer, people(session, people), key()).id();
        samples.holdEnded(booking);
        bookings.expireDueHolds();
        return booking;
    }

    private static DomainException refused(Runnable action) {
        return catchThrowableOfType(DomainException.class, action::run);
    }

    private static String code(Runnable action) {
        DomainException refused = refused(action);
        assertThat(refused).as("must be refused").isNotNull();
        return refused.errorCode();
    }
}
