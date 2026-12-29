package tn.exploretunisia.booking.schedule;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import tn.exploretunisia.booking.BookingIntegrationTest;
import tn.exploretunisia.booking.BookingSamples;
import tn.exploretunisia.booking.booking.adapter.in.web.dto.CancellationStep;
import tn.exploretunisia.booking.booking.adapter.in.web.dto.CreateBookingRequest;
import tn.exploretunisia.booking.booking.application.BookingService;
import tn.exploretunisia.booking.booking.domain.BookingStatus;
import tn.exploretunisia.booking.schedule.adapter.in.web.dto.CreateScheduleRequest;
import tn.exploretunisia.booking.schedule.adapter.in.web.dto.ProviderScheduleResponse;
import tn.exploretunisia.booking.schedule.application.ScheduleService;
import tn.exploretunisia.booking.schedule.domain.ScheduleStatus;
import tn.exploretunisia.commons.error.DomainException;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static tn.exploretunisia.booking.BookingSamples.PRICE;
import static tn.exploretunisia.booking.BookingSamples.inDays;
import static tn.exploretunisia.booking.BookingSamples.key;
import static tn.exploretunisia.booking.BookingSamples.people;

class SessionRulesIT extends BookingIntegrationTest {

    @Autowired
    private ScheduleService sessions;
    @Autowired
    private BookingService bookings;
    @Autowired
    private BookingSamples samples;

    private final UUID activity = UUID.randomUUID();
    private final UUID provider = UUID.randomUUID();

    @BeforeEach
    void aPublishedActivity() {
        samples.activity(activity, provider, "PUBLISHED", PRICE, 1);
    }

    @Test
    void theTimeIsTheTimeInTunisiaAndTheEndFollowsFromTheDuration() {
        LocalDateTime morning = inDays(5).toLocalDate().atTime(0, 30);
        ProviderScheduleResponse session = create(morning, 8, null, 0).getFirst();
        assertThat(session.startAt()).isEqualTo(morning.minusHours(1).toInstant(ZoneOffset.UTC));
        assertThat(Duration.between(session.startAt(), session.endAt())).isEqualTo(Duration.ofMinutes(120));
        assertThat(sessions.listForProvider(provider, morning.toLocalDate(), morning.toLocalDate())).containsExactly(session);
        assertThat(sessions.listForProvider(provider, morning.toLocalDate().minusDays(1), morning.toLocalDate().minusDays(1))).isEmpty();
        assertThat(sessions.listForProvider(UUID.randomUUID(), morning.toLocalDate(), morning.toLocalDate())).isEmpty();
    }

    @Test
    void theSameSessionEveryWeekIsCreatedAsAWhole() {
        LocalDateTime first = inDays(5);
        assertThat(create(first, 8, null, 3)).extracting(ProviderScheduleResponse::startAt)
                .containsExactly(at(first), at(first.plusWeeks(1)), at(first.plusWeeks(2)), at(first.plusWeeks(3)));
        assertThat(code(() -> create(first.minusWeeks(1).plusWeeks(0), 8, null, 0))).isEqualTo("SESSION_TOO_SOON");
        LocalDateTime overlapping = first.plusWeeks(3);
        assertThat(code(() -> create(overlapping, 8, null, 2))).isEqualTo("SESSION_EXISTS");
        assertThat(sessions.listBookable(activity, null)).as("none of the refused ones stays").hasSize(4);
    }

    @Test
    void aSessionIsNeverDearerThanTheApprovedPrice() {
        assertThat(code(() -> create(inDays(4), 8, PRICE + 1, 0))).isEqualTo("SESSION_PRICE_TOO_HIGH");
        UUID cheaper = create(inDays(4), 8, 40_000L, 0).getFirst().id();
        UUID usual = create(inDays(5), 8, PRICE, 0).getFirst().id();
        assertThat(prices()).containsExactly(40_000L, PRICE);

        samples.activity(activity, provider, "PUBLISHED", 30_000, 2);
        assertThat(prices()).as("the approved price fell").containsExactly(30_000L, 30_000L);
        assertThat(code(() -> bookings.create(UUID.randomUUID(), people(cheaper, 1), key()))).isEqualTo("PRICE_CHANGED");
        samples.activity(activity, provider, "PUBLISHED", 70_000, 3);
        assertThat(prices()).as("only a session without its own price follows").containsExactly(40_000L, 70_000L);
        assertThat(usual).isNotNull();
    }

    @Test
    void theNumberOfPlacesHasLimits() {
        assertThat(code(() -> create(inDays(4), 11, null, 0))).isEqualTo("SESSION_TOO_LARGE");
        UUID session = create(inDays(4), 5, null, 0).getFirst().id();
        bookings.create(UUID.randomUUID(), people(session, 3), key());
        assertThat(code(() -> sessions.changeCapacity(provider, session, 2))).isEqualTo("SESSION_PLACES_TAKEN");
        assertThat(code(() -> sessions.changeCapacity(provider, session, 11))).isEqualTo("SESSION_TOO_LARGE");
        assertThat(sessions.changeCapacity(provider, session, 3).capacity()).isEqualTo(3);
        assertThat(code(() -> bookings.create(UUID.randomUUID(), people(session, 1), key()))).isEqualTo("SCHEDULE_SOLD_OUT");
    }

    @Test
    void aSmallerApprovedGroupAlsoCountsForOpenSessionsAndLatePayments() {
        UUID session = create(inDays(4), 8, null, 0).getFirst().id();
        UUID late = bookings.create(UUID.randomUUID(), people(session, 2), key()).id();
        bookings.create(UUID.randomUUID(), people(session, 3), key());
        samples.holdEnded(late);
        bookings.expireDueHolds();
        samples.activity(activity, provider, "PUBLISHED", PRICE, 2, 4, "FLEXIBLE");

        assertThat(sessions.getBookable(activity, session).remainingCapacity()).isEqualTo(1);
        assertThat(code(() -> bookings.create(UUID.randomUUID(), people(session, 2), key()))).isEqualTo("SCHEDULE_SOLD_OUT");
        bookings.paymentSucceeded(UUID.randomUUID(), late, "paid");
        assertThat(samples.bookingEvents(late)).endsWith("booking.refund-required.v1");
        bookings.create(UUID.randomUUID(), people(session, 1), key());
        assertThat(samples.reserved(session)).isEqualTo(4);
        samples.activity(activity, provider, "PUBLISHED", PRICE, 3, 2, "FLEXIBLE");
        assertThat(sessions.getBookable(activity, session).remainingCapacity()).isZero();
    }

    @Test
    void nobodyAgreesToAnotherPolicyUnseen() {
        UUID session = create(inDays(4), 8, null, 0).getFirst().id();
        samples.activity(activity, provider, "PUBLISHED", PRICE, 2, 10, "STRICT");
        assertThat(code(() -> bookings.create(UUID.randomUUID(), people(session, 1), key()))).isEqualTo("POLICY_CHANGED");
        assertThat(samples.reserved(session)).isZero();
    }

    /** The name of a rule stays when its numbers change in the configuration. */
    @Test
    void nobodyAgreesToOtherNumbersOfTheSamePolicyUnseen() {
        UUID session = create(inDays(4), 8, null, 0).getFirst().id();
        assertThat(code(() -> bookings.create(UUID.randomUUID(), saw(session, new CancellationStep(12, 100)), key()))).isEqualTo("POLICY_CHANGED");
        assertThat(samples.reserved(session)).isZero();
        assertThat(bookings.create(UUID.randomUUID(), saw(session, new CancellationStep(24, 100)), key()).cancellationSteps())
                .containsExactly(new CancellationStep(24, 100));
    }

    private static CreateBookingRequest saw(UUID session, CancellationStep step) {
        return new CreateBookingRequest(session, 1, 0, "Amel Test", "+216 20 000 000", PRICE, "FLEXIBLE", List.of(step), "ar", null, null);
    }

    @Test
    void laterSessionsAreListedFromADay() {
        LocalDateTime first = inDays(5);
        create(first, 8, null, 2);
        assertThat(sessions.listBookable(activity, first.plusWeeks(1).toLocalDate())).hasSize(2);
        UUID session = sessions.listBookable(activity, null).getFirst().id();
        assertThat(code(() -> sessions.getBookable(UUID.randomUUID(), session))).isEqualTo("SCHEDULE_NOT_FOUND");
        sessions.close(provider, session);
        assertThat(code(() -> sessions.getBookable(activity, session))).isEqualTo("SCHEDULE_NOT_FOUND");
    }

    @Test
    void onlyThePublishedActivityOfThisProviderGetsSessions() {
        assertThat(code(() -> sessions.create(UUID.randomUUID(), activity, new CreateScheduleRequest(inDays(4), 5, null, 0))))
                .isEqualTo("ACTIVITY_NOT_FOUND");
        samples.activity(activity, provider, "SUSPENDED", PRICE, 2);
        assertThat(code(() -> create(inDays(4), 5, null, 0))).isEqualTo("ACTIVITY_NOT_AVAILABLE");
    }

    @Test
    void aClosedSessionKeepsItsBookingsButTakesNoMore() {
        UUID session = create(inDays(4), 5, null, 0).getFirst().id(), customer = UUID.randomUUID();
        UUID booking = bookings.create(customer, people(session, 1), key()).id();
        assertThat(sessions.close(provider, session).status()).isEqualTo(ScheduleStatus.CLOSED);
        assertThat(code(() -> bookings.create(customer, people(session, 1), key()))).isEqualTo("SESSION_CLOSED");
        bookings.paymentSucceeded(UUID.randomUUID(), booking, "paid");
        assertThat(bookings.getForCustomer(booking, customer).status()).isEqualTo(BookingStatus.CONFIRMED);
        sessions.reopen(provider, session);
        bookings.create(customer, people(session, 1), key());
    }

    @Test
    void cancellingASessionEndsUnpaidBookingsForGood() {
        UUID session = create(inDays(4), 5, null, 0).getFirst().id(), customer = UUID.randomUUID();
        UUID booking = bookings.create(customer, people(session, 2), key()).id();
        bookings.cancelSession(session, provider, "storm");
        assertThat(bookings.getForCustomer(booking, customer).status()).isEqualTo(BookingStatus.CANCELLED);
        assertThat(samples.reserved(session)).isZero();
        assertThat(code(() -> sessions.reopen(provider, session))).isEqualTo("SESSION_OVER");
        bookings.paymentSucceeded(UUID.randomUUID(), booking, "paid");
        assertThat(samples.bookingEvents(booking)).endsWith("booking.refund-required.v1");
        assertThat(create(inDays(4), 5, null, 0)).as("the same time is free again").hasSize(1);
    }

    @Test
    void someoneElsesSessionDoesNotExist() {
        UUID session = create(inDays(4), 5, null, 0).getFirst().id(), stranger = UUID.randomUUID();
        assertThat(code(() -> sessions.get(stranger, session))).isEqualTo("SCHEDULE_NOT_FOUND");
        assertThat(code(() -> sessions.changeCapacity(stranger, session, 2))).isEqualTo("SCHEDULE_NOT_FOUND");
        assertThat(code(() -> sessions.close(stranger, session))).isEqualTo("SCHEDULE_NOT_FOUND");
        assertThat(code(() -> sessions.reopen(stranger, session))).isEqualTo("SCHEDULE_NOT_FOUND");
    }

    private List<ProviderScheduleResponse> create(LocalDateTime start, int places, Long price, int weeks) {
        return sessions.create(provider, activity, new CreateScheduleRequest(start, places, price, weeks));
    }

    private List<Long> prices() {
        return sessions.listBookable(activity, null).stream().map(session -> session.priceAmount()).toList();
    }

    private static java.time.Instant at(LocalDateTime local) {
        return local.atZone(ScheduleService.TUNISIA).toInstant();
    }

    private static String code(Runnable action) {
        DomainException refused = catchThrowableOfType(DomainException.class, action::run);
        assertThat(refused).as("must be refused").isNotNull();
        return refused.errorCode();
    }
}
