package tn.exploretunisia.booking.booking;

import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import tn.exploretunisia.booking.BookingIntegrationTest;
import tn.exploretunisia.booking.BookingSamples;
import tn.exploretunisia.booking.booking.adapter.in.web.dto.CreateBookingRequest;
import tn.exploretunisia.booking.booking.application.BookingService;
import tn.exploretunisia.booking.booking.domain.BookingStatus;
import tn.exploretunisia.commons.error.DomainException;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static tn.exploretunisia.booking.BookingSamples.key;
import static tn.exploretunisia.booking.BookingSamples.people;

/** What must stay true when everything happens at the same moment. */
class BookingConcurrencyIT extends BookingIntegrationTest {

    @Autowired
    private BookingService bookings;
    @Autowired
    private BookingSamples samples;

    @Test
    void onlyOneOfFiftyGetsTheLastPlace() {
        UUID session = samples.session(1);
        List<String> results = together(IntStream.range(0, 50).<Callable<String>>mapToObj(i -> () -> {
            try {
                bookings.create(UUID.randomUUID(), people(session, 1), key());
                return "booked";
            } catch (DomainException refused) {
                return refused.errorCode();
            }
        }).toList());
        assertThat(results).containsOnlyOnce("booked").filteredOn(result -> !result.equals("booked"))
                .hasSize(49).containsOnly("SCHEDULE_SOLD_OUT");
        assertThat(samples.reserved(session)).isEqualTo(1);
    }

    @Test
    void theSameRequestTwentyTimesMakesOneBooking() {
        UUID session = samples.session(10), customer = UUID.randomUUID();
        List<UUID> results = together(IntStream.range(0, 20)
                .<Callable<UUID>>mapToObj(i -> () -> bookings.create(customer, people(session, 1), "same-key").id()).toList());
        assertThat(results).hasSize(20).containsOnly(results.getFirst());
        assertThat(samples.reserved(session)).isEqualTo(1);

        CreateBookingRequest other = new CreateBookingRequest(session, 1, 0, "Someone Else", "+216 20 000 000", 50_000L, "FLEXIBLE", null, "ar", null, null);
        assertThatThrownBy(() -> bookings.create(customer, other, "same-key"))
                .isInstanceOfSatisfying(DomainException.class,
                        ex -> assertThat(ex.errorCode()).isEqualTo("IDEMPOTENCY_KEY_REUSED"));
    }

    /** The payment arrives while the hold expires and the traveler gives up: whoever is first, the places add up. */
    @RepeatedTest(10)
    void expiryPaymentAndCancellationAtTheSameMoment() {
        UUID session = samples.session(5), customer = UUID.randomUUID();
        UUID booking = bookings.create(customer, people(session, 2), key()).id();
        samples.holdEnded(booking);
        together(List.of(
                () -> bookings.expireDueHolds(),
                () -> { bookings.paymentSucceeded(UUID.randomUUID(), booking, "paid"); return null; },
                () -> {
                    try {
                        return bookings.requestCancellation(booking, customer, null, null);
                    } catch (DomainException tooLate) {
                        return null;
                    }
                }));
        BookingStatus status = bookings.getForCustomer(booking, customer).status();
        assertThat(status).isIn(BookingStatus.CONFIRMED, BookingStatus.CANCELLED);
        assertThat(samples.reserved(session)).isEqualTo(status == BookingStatus.CONFIRMED ? 2 : 0);
        assertThat(samples.bookingEvents(booking).contains("booking.refund-required.v1"))
                .as("the money is kept or given back, never both").isEqualTo(status == BookingStatus.CANCELLED);
        assertThat(samples.events("booking.booking.v1", booking))
                .extracting(event -> event.get("aggregateVersion").asLong()).isSorted().doesNotHaveDuplicates();
    }

    /** Before, the job kept sessions locked while it waited for a booking that somebody else was changing. */
    @RepeatedTest(5)
    void manyHoldsExpireWhileTheirOwnersCancel() {
        UUID session = samples.session(10);
        List<UUID[]> holds = IntStream.range(0, 10).mapToObj(i -> {
            UUID customer = UUID.randomUUID();
            return new UUID[]{bookings.create(customer, people(session, 1), key()).id(), customer};
        }).toList();
        holds.forEach(hold -> samples.holdEnded(hold[0]));
        together(Stream.concat(Stream.<Callable<Object>>of(bookings::expireDueHolds, bookings::expireDueHolds),
                holds.reversed().stream().map(hold -> () -> {
                    try {
                        return bookings.requestCancellation(hold[0], hold[1], null, null);
                    } catch (DomainException tooLate) {
                        return null;
                    }
                })).toList());
        assertThat(samples.reserved(session)).isZero();
        assertThat(holds).allSatisfy(hold -> assertThat(samples.bookingEvents(hold[0])).hasSize(2));
    }

    private static <T> List<T> together(List<Callable<T>> actions) {
        CountDownLatch start = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(actions.size())) {
            List<Future<T>> results = actions.stream().map(action -> pool.submit(() -> {
                start.await();
                return action.call();
            })).toList();
            start.countDown();
            return results.stream().map(BookingConcurrencyIT::get).toList();
        }
    }

    private static <T> T get(Future<T> result) {
        try {
            return result.get();
        } catch (Exception ex) {
            throw new AssertionError(ex);
        }
    }
}
