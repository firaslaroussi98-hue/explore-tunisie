package tn.exploretunisia.booking.booking;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import tn.exploretunisia.booking.BookingIntegrationTest;
import tn.exploretunisia.booking.BookingSamples;
import tn.exploretunisia.booking.activity.application.ActivityDirectory;
import tn.exploretunisia.booking.activity.domain.ActivityCopy;
import tn.exploretunisia.booking.booking.adapter.in.web.dto.CreateBookingRequest;
import tn.exploretunisia.booking.booking.application.BookingService;
import tn.exploretunisia.commons.work.WaitingWork;
import tn.exploretunisia.commons.work.WaitingWorkCounter;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static tn.exploretunisia.booking.BookingSamples.PRICE;
import static tn.exploretunisia.booking.BookingSamples.key;
import static tn.exploretunisia.booking.BookingSamples.people;

/** Staff suspend an activity or a provider while people have paid for a date. */
class DatesInDoubtIT extends BookingIntegrationTest {

    private static final String IN_DOUBT = "booking.in-doubt.v1";
    private static final String BACK_ON = "booking.back-on.v1";

    @Autowired
    private BookingService bookings;
    @Autowired
    private ActivityDirectory directory;
    @Autowired
    private BookingSamples samples;
    @Autowired
    private WaitingWorkCounter counter;

    private final UUID activity = UUID.randomUUID();
    private final UUID provider = UUID.randomUUID();

    @Test
    void whoPaidHearsOfASuspensionOnceAndOfItsEnd() {
        UUID past = session(), over = paid(past);
        samples.sessionEnded(past, 1);
        UUID session = session();
        UUID paid = paid(session), unpaid = held(session);
        long before = samples.events("booking.booking.v1", paid).getLast().get("aggregateVersion").asLong();
        int waiting = waiting();

        samples.activity(activity, provider, "SUSPENDED", PRICE, 2);
        samples.activity(activity, provider, "SUSPENDED", PRICE, 3); // another change, nothing new for the travelers
        samples.activity(activity, provider, "PUBLISHED", PRICE, 2); // older, arrives late
        assertThat(samples.bookingEvents(paid)).endsWith("booking.confirmed.v1", IN_DOUBT);
        assertThat(samples.events("booking.booking.v1", paid).getLast().get("aggregateVersion").asLong())
                .as("the booking itself did not change").isEqualTo(before);
        assertThat(samples.bookingEvents(unpaid)).doesNotContain(IN_DOUBT);
        assertThat(samples.bookingEvents(over)).doesNotContain(IN_DOUBT);
        assertThat(waiting()).isEqualTo(waiting + 1);

        bookings.paymentSucceeded(UUID.randomUUID(), unpaid, "paid");
        assertThat(samples.bookingEvents(unpaid)).as("paid after the suspension").endsWith("booking.confirmed.v1", IN_DOUBT);

        samples.activity(activity, provider, "PUBLISHED", PRICE, 4);
        assertThat(samples.bookingEvents(paid)).endsWith(IN_DOUBT, BACK_ON);
        assertThat(waiting()).isEqualTo(waiting);
    }

    @Test
    void aSuspendedProviderPutsAllDatesInDoubtButNobodyIsToldTwice() {
        UUID second = UUID.randomUUID();
        UUID one = paid(session()), other = paid(session(second));
        samples.activity(activity, provider, "SUSPENDED", PRICE, 2);
        provider("SUSPENDED", 2);
        assertThat(samples.bookingEvents(one)).endsWith("booking.confirmed.v1", IN_DOUBT);
        assertThat(samples.bookingEvents(other)).endsWith("booking.confirmed.v1", IN_DOUBT);

        samples.activity(second, provider, "SUSPENDED", PRICE, 2);
        samples.activity(second, provider, "PUBLISHED", PRICE, 3);
        assertThat(samples.bookingEvents(other)).as("the provider is still suspended").doesNotContain(BACK_ON);
        provider("ACTIVE", 3);
        assertThat(samples.bookingEvents(other)).endsWith(IN_DOUBT, BACK_ON);
        assertThat(samples.bookingEvents(one)).as("this activity is still suspended").doesNotContain(BACK_ON);

        samples.activity(activity, provider, "ARCHIVED", PRICE, 3);
        assertThat(samples.bookingEvents(one)).doesNotContain(BACK_ON);
    }

    @Test
    void whoPaidForATripWithNightsHearsThatTheLicenceIsGoneAndBack() {
        UUID trip = UUID.randomUUID();
        licence(trip, true, 1);
        UUID nights = samples.session(trip, provider, 9, 20);
        UUID paid = trip(nights), unpaid = bookings.create(UUID.randomUUID(), onTrip(nights), key()).id(), day = paid(session());
        int waiting = waiting();

        licence(false, 2);
        licence(false, 3); // another change, nothing new for the travelers
        licence(true, 1); // older, arrives late
        assertThat(samples.bookingEvents(paid)).endsWith("booking.confirmed.v1", IN_DOUBT);
        assertThat(samples.bookingEvents(day)).as("without nights no licence is needed").doesNotContain(IN_DOUBT);
        assertThat(samples.bookingEvents(unpaid)).doesNotContain(IN_DOUBT);
        assertThat(waiting()).isEqualTo(waiting + 1);

        bookings.paymentSucceeded(UUID.randomUUID(), unpaid, "paid");
        assertThat(samples.bookingEvents(unpaid)).as("paid after the loss").endsWith("booking.confirmed.v1", IN_DOUBT);

        licence(true, 4);
        assertThat(samples.bookingEvents(paid)).endsWith(IN_DOUBT, BACK_ON);
        assertThat(samples.bookingEvents(unpaid)).endsWith(IN_DOUBT, BACK_ON);
        assertThat(samples.bookingEvents(day)).doesNotContain(BACK_ON);
        assertThat(waiting()).isEqualTo(waiting);
    }

    @Test
    void aTripIsBackOnOnlyWhenNoReasonIsLeftAndNobodyIsToldTwice() {
        UUID trip = UUID.randomUUID();
        licence(trip, true, 1);
        UUID paid = trip(samples.session(trip, provider, 9, 20)), day = paid(session());

        licence(false, 2);
        tripIs(trip, "SUSPENDED", 2);
        directory.providerChanged(UUID.randomUUID(), 3, provider, "SUSPENDED", false);
        assertThat(samples.bookingEvents(paid)).as("told once").endsWith("booking.confirmed.v1", IN_DOUBT);
        assertThat(samples.bookingEvents(day)).endsWith("booking.confirmed.v1", IN_DOUBT);

        directory.providerChanged(UUID.randomUUID(), 4, provider, "ACTIVE", false);
        assertThat(samples.bookingEvents(day)).endsWith(IN_DOUBT, BACK_ON);
        tripIs(trip, "PUBLISHED", 3);
        assertThat(samples.bookingEvents(paid)).as("the licence is still missing").doesNotContain(BACK_ON);

        licence(true, 5);
        assertThat(samples.bookingEvents(paid)).endsWith("booking.confirmed.v1", IN_DOUBT, BACK_ON);
    }

    @Test
    void aLicenceThatChangesDuringASuspensionCountsAtItsEnd() {
        UUID trip = UUID.randomUUID();
        licence(trip, true, 1);
        UUID paid = trip(samples.session(trip, provider, 9, 20));
        directory.providerChanged(UUID.randomUUID(), 2, provider, "SUSPENDED", true);
        directory.providerChanged(UUID.randomUUID(), 3, provider, "SUSPENDED", false);
        directory.providerChanged(UUID.randomUUID(), 4, provider, "ACTIVE", false);
        assertThat(samples.bookingEvents(paid)).endsWith("booking.confirmed.v1", IN_DOUBT);
        directory.providerChanged(UUID.randomUUID(), 5, provider, "SUSPENDED", false);
        directory.providerChanged(UUID.randomUUID(), 6, provider, "SUSPENDED", true);
        assertThat(samples.bookingEvents(paid)).endsWith("booking.confirmed.v1", IN_DOUBT);
        directory.providerChanged(UUID.randomUUID(), 7, provider, "ACTIVE", true);
        assertThat(samples.bookingEvents(paid)).endsWith("booking.confirmed.v1", IN_DOUBT, BACK_ON);
    }

    @Test
    void aNewVersionWithoutNightsNeedsNoLicenceSoTheTripIsBackOn() {
        UUID trip = UUID.randomUUID();
        licence(trip, true, 1);
        UUID paid = trip(samples.session(trip, provider, 9, 20));
        licence(false, 2);
        directory.activityChanged(UUID.randomUUID(), 2, new ActivityCopy(trip, provider, "PUBLISHED", "Sahara", 10 * 60, 1, 10, PRICE, "TND",
                "TRIP", false, 0, 240, List.of()));
        assertThat(samples.bookingEvents(paid)).endsWith(IN_DOUBT, BACK_ON);
        licence(true, 3);
        assertThat(samples.bookingEvents(paid)).as("told once").containsOnlyOnce(BACK_ON);
    }

    @Test
    void anOldOutingOfMoreThanADayNeedsTheLicenceToo() {
        UUID trip = UUID.randomUUID();
        licence(trip, true, 1);
        UUID paid = trip(samples.session(trip, provider, 9, 20));
        directory.activityChanged(UUID.randomUUID(), 2, new ActivityCopy(trip, provider, "PUBLISHED", "Sahara", 30 * 60, 1, 10, PRICE, "TND",
                "TRIP", false, 0, 240, List.of()));
        licence(false, 2);
        assertThat(samples.bookingEvents(paid)).endsWith("booking.confirmed.v1", IN_DOUBT);
        licence(true, 3);
        assertThat(samples.bookingEvents(paid)).endsWith(IN_DOUBT, BACK_ON);
    }

    private void licence(UUID trip, boolean licensed, long version) {
        samples.trip(trip, provider, version, licensed);
    }

    private void licence(boolean licensed, long version) {
        directory.providerChanged(UUID.randomUUID(), version, provider, "ACTIVE", licensed);
    }

    private void tripIs(UUID trip, String status, long version) {
        directory.activityChanged(UUID.randomUUID(), version, new ActivityCopy(trip, provider, status, "Sahara", 57 * 60, 1, 10, PRICE, "TND",
                "TRIP", false, 2, 240, List.of()));
    }

    private static CreateBookingRequest onTrip(UUID session) {
        return new CreateBookingRequest(session, 1, 0, "Amel Test", "+216 20 000 000", PRICE, "TRIP", null, "ar", null, null);
    }

    private UUID trip(UUID session) {
        UUID booking = bookings.create(UUID.randomUUID(), onTrip(session), key()).id();
        bookings.paymentSucceeded(UUID.randomUUID(), booking, "paid");
        return booking;
    }

    private int waiting() {
        return counter.count().stream().filter(work -> work.work().equals("dates-in-doubt")).mapToInt(WaitingWork.Counted::count).sum();
    }

    private void provider(String status, long version) {
        directory.providerChanged(UUID.randomUUID(), version, provider, status, false);
    }

    private UUID session() {
        return session(activity);
    }

    private UUID session(UUID of) {
        samples.activity(of, provider, "PUBLISHED", PRICE, 1);
        return samples.session(of, provider, 9);
    }

    private UUID held(UUID session) {
        return bookings.create(UUID.randomUUID(), people(session, 1), key()).id();
    }

    private UUID paid(UUID session) {
        UUID booking = held(session);
        bookings.paymentSucceeded(UUID.randomUUID(), booking, "paid");
        return booking;
    }
}
