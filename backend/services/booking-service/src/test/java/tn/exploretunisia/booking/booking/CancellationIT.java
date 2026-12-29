package tn.exploretunisia.booking.booking;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.security.core.context.SecurityContextHolder;
import tn.exploretunisia.booking.BookingIntegrationTest;
import tn.exploretunisia.booking.BookingSamples;
import tn.exploretunisia.booking.booking.adapter.in.web.dto.CreateBookingRequest;
import tn.exploretunisia.booking.booking.application.BookingService;
import tn.exploretunisia.booking.booking.application.BookingService.SupportRefund;
import tn.exploretunisia.booking.booking.domain.BookingStatus;
import tn.exploretunisia.booking.booking.domain.CancelledBy;
import tn.exploretunisia.commons.audit.AuditRecorder;
import tn.exploretunisia.commons.history.HistoryLog;
import tn.exploretunisia.commons.error.DomainException;
import tn.exploretunisia.commons.kafka.FailedEvents;
import tn.exploretunisia.testsupport.AuditLogContract;
import tn.exploretunisia.testsupport.HistoryContract;
import tn.exploretunisia.testsupport.FailedEventsContract;
import tools.jackson.databind.JsonNode;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static tn.exploretunisia.booking.BookingSamples.PRICE;
import static tn.exploretunisia.booking.BookingSamples.key;

/** Who may cancel a paid booking, until when, and what is given back. */
class CancellationIT extends BookingIntegrationTest implements AuditLogContract, FailedEventsContract, HistoryContract {

    @Autowired
    private HistoryLog historyLog;
    @Autowired
    private BookingService bookings;
    @Autowired
    private BookingSamples samples;
    @Autowired
    private JdbcClient jdbc;
    @Autowired
    private AuditRecorder audit;
    @Autowired
    private PlatformTransactionManager transactions;

    private final UUID customer = UUID.randomUUID();
    private final UUID activity = UUID.randomUUID();
    private final UUID provider = UUID.randomUUID();

    @Autowired
    private FailedEvents failedEvents;

    @Override
    public FailedEventTools failedEventTools() {
        return new FailedEventTools(failedEvents, jdbc, "payment.payment.v1");
    }

    @Override
    public HistoryTools historyTools() {
        return new HistoryTools(historyLog, jdbc, transactions, Set.of("activity_copy", "provider_copy", "customer_closure", "provider_pause", "partner_copy", "partner_pause", "booking_status_history"));
    }

    @Override
    public Tools auditTools() {
        return new Tools(audit, jdbc, transactions);
    }

    @AfterEach
    void nobodyIsSignedIn() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void theRefundIsTheOneTheTravelerSaw() {
        UUID session = session("MODERATE", 5), booking = paid(session, "MODERATE");
        samples.startsIn(session, Duration.ofHours(80));
        assertThat(bookings.getForCustomer(booking, customer).refundIfCancelled()).isEqualTo(PRICE);
        samples.startsIn(session, Duration.ofHours(30));
        assertThat(bookings.getForCustomer(booking, customer).refundIfCancelled()).isEqualTo(PRICE / 2);

        DomainException changed = refused(() -> bookings.requestCancellation(booking, customer, PRICE, null));
        assertThat(changed.errorCode()).isEqualTo("REFUND_CHANGED");
        assertThat(changed.facts()).isEqualTo(Map.of("refundAmount", PRICE / 2, "refundCurrency", "TND"));
        assertThat(refused(() -> bookings.requestCancellation(booking, customer, null, null)).errorCode()).isEqualTo("REFUND_CHANGED");
        assertThat(samples.reserved(session)).isEqualTo(1);

        var cancelled = bookings.requestCancellation(booking, customer, PRICE / 2, "ill");
        assertThat(cancelled.status()).isEqualTo(BookingStatus.CANCELLED);
        assertThat(cancelled.refundAmount()).isEqualTo(PRICE / 2);
        assertThat(cancelled.cancelledBy()).isEqualTo(CancelledBy.TRAVELER);
        assertThat(cancelled.refundIfCancelled()).isNull();
        assertThat(samples.reserved(session)).as("the places are free at once").isZero();
        assertThat(bookings.requestCancellation(booking, customer, PRICE / 2, null)).as("pressed twice").isEqualTo(cancelled);
        assertThat(samples.bookingEvents(booking)).containsExactly("booking.created.v1", "booking.confirmed.v1", "booking.cancelled.v1");
        JsonNode event = cancelledEvent(booking);
        assertThat(event.get("refundAmount").asLong()).isEqualTo(PRICE / 2);
        assertThat(event.get("cancelledBy").asString()).isEqualTo("TRAVELER");
        assertThat(event.toString()).as("the words of a person stay here").doesNotContain("ill\"");
    }

    @Test
    void nothingComesBackLateAndNobodyCancelsAfterTheStart() {
        UUID session = session("STRICT", 5), late = paid(session, "STRICT"), later = paid(session, "STRICT");
        assertThat(bookings.getForCustomer(late, customer).refundIfCancelled()).as("three days before").isZero();
        assertThat(bookings.getForCustomer(late, customer).refundFallsAt()).isNull();
        assertThat(bookings.requestCancellation(late, customer, 0L, null).refundAmount()).isZero();
        assertThat(cancelledEvent(late).get("refundAmount").asLong()).isZero();

        samples.startsIn(session, Duration.ofSeconds(-1));
        assertThat(bookings.getForCustomer(later, customer).refundIfCancelled()).isNull();
        assertThat(refused(() -> bookings.requestCancellation(later, customer, 0L, null)).errorCode()).isEqualTo("CANCELLATION_TOO_LATE");
        samples.sessionEnded(session, 1);
        bookings.markNoShow(later, provider);
        assertThat(refused(() -> bookings.requestCancellation(later, customer, 0L, null)).errorCode()).isEqualTo("BOOKING_INVALID_STATE");
    }

    @Test
    void aBookingKeepsTheRuleItWasMadeWith() {
        UUID session = session("FLEXIBLE", 5), booking = paid(session, "FLEXIBLE");
        samples.activity(activity, provider, "PUBLISHED", PRICE, 2, 10, "STRICT");
        assertThat(bookings.getForCustomer(booking, customer).refundIfCancelled()).isEqualTo(PRICE);
    }

    @Test
    void anUnpaidBookingSaysNoAmount() {
        UUID booking = held(session("FLEXIBLE", 5), "FLEXIBLE");
        assertThat(bookings.requestCancellation(booking, customer, null, null).refundAmount()).isNull();
        assertThat(cancelledEvent(booking).has("refundAmount")).as("whatever still comes goes back").isFalse();
    }

    @Test
    void theProviderGivesEverythingBackAlsoAfterTheStart() {
        UUID session = session("STRICT", 5), paid = paid(session, "STRICT"), unpaid = held(session, "STRICT");
        samples.startsIn(session, Duration.ofMinutes(-30));
        bookings.cancelSession(session, provider, "Storm");
        var seen = bookings.getForCustomer(paid, customer);
        assertThat(seen.status()).isEqualTo(BookingStatus.CANCELLED);
        assertThat(seen.cancelledBy()).isEqualTo(CancelledBy.PROVIDER);
        assertThat(seen.cancellationReason()).isEqualTo("Storm");
        assertThat(seen.refundAmount()).isEqualTo(PRICE);
        assertThat(cancelledEvent(paid).get("refundAmount").asLong()).isEqualTo(PRICE);
        assertThat(cancelledEvent(paid).toString()).doesNotContain("Storm");
        assertThat(cancelledEvent(unpaid).has("refundAmount")).isFalse();
        assertThat(samples.reserved(session)).isZero();
        assertThat(refused(() -> bookings.cancelSession(session, provider, "again")).errorCode()).isEqualTo("SESSION_OVER");

        UUID over = samples.session(2);
        samples.sessionEnded(over, 1);
        assertThat(refused(() -> bookings.cancelSession(over, samples.providerOf(over), "late")).errorCode()).isEqualTo("SESSION_OVER");
    }

    @Test
    void supportChoosesTheRuleOrEverythingAndItIsWrittenDown() {
        UUID session = session("STRICT", 5), byRule = paid(session, "STRICT"), full = paid(session, "STRICT"), staff = UUID.randomUUID();
        AuditLogContract.signIn(staff);
        assertThat(bookings.getForSupport(byRule).refundByRule()).isZero();
        assertThat(refused(() -> bookings.cancelBySupport(byRule, SupportRefund.BY_RULE, PRICE, "x")).errorCode()).isEqualTo("REFUND_CHANGED");
        assertThat(refused(() -> bookings.cancelBySupport(byRule, SupportRefund.FULL, 0L, "x")).errorCode()).isEqualTo("REFUND_CHANGED");
        bookings.cancelBySupport(byRule, SupportRefund.BY_RULE, 0L, "Asked by phone");
        samples.startsIn(session, Duration.ofHours(-3));
        var seen = bookings.cancelBySupport(full, SupportRefund.FULL, PRICE, "The provider did not come");
        assertThat(seen.refundAmount()).isEqualTo(PRICE);
        assertThat(cancelledEvent(byRule).get("refundAmount").asLong()).isZero();
        assertThat(cancelledEvent(full).get("refundAmount").asLong()).isEqualTo(PRICE);
        assertThat(cancelledEvent(full).toString()).doesNotContain("did not come");
        assertThat(refused(() -> bookings.cancelBySupport(full, SupportRefund.FULL, PRICE, "again")).errorCode()).isEqualTo("BOOKING_INVALID_STATE");
        assertThat(audited(full)).containsExactly(staff + " BOOKING_CANCELLED FULL, 50000 of 50000 TND back: The provider did not come");
        assertThat(audited(byRule)).containsExactly(staff + " BOOKING_CANCELLED BY_RULE, 0 of 50000 TND back: Asked by phone");
    }

    @Test
    void supportCancelsADateOfASuspendedActivityButNeverForThemselves() {
        UUID session = session("STRICT", 5), booking = paid(session, "STRICT"), staff = UUID.randomUUID();
        samples.activity(activity, provider, "SUSPENDED", PRICE, 2, 10, "STRICT");
        AuditLogContract.signIn(customer);
        assertThat(refused(() -> bookings.cancelSessionBySupport(session, "mine")).errorCode()).isEqualTo("OWN_BOOKING");
        assertThat(audited(session)).isEmpty();
        AuditLogContract.signIn(staff);
        bookings.cancelSessionBySupport(session, "Suspended");
        assertThat(bookings.getForCustomer(booking, customer).cancelledBy()).isEqualTo(CancelledBy.SUPPORT);
        assertThat(cancelledEvent(booking).get("refundAmount").asLong()).isEqualTo(PRICE);
        assertThat(audited(session)).containsExactly(staff + " SESSION_CANCELLED Suspended");
    }

    @Test
    void bothSidesCancelAtTheSameMomentAndTheMoneyGoesBackOnce() throws Exception {
        for (int round = 0; round < 5; round++) {
            UUID session = samples.session(5), booking = paid(session, "FLEXIBLE");
            UUID owner = samples.providerOf(session);
            try (var pool = Executors.newFixedThreadPool(4)) {
                Callable<Object> traveler = () -> quietly(() -> bookings.requestCancellation(booking, customer, PRICE, null));
                Callable<Object> date = () -> quietly(() -> bookings.cancelSession(session, owner, "Storm"));
                for (var result : pool.invokeAll(List.of(traveler, date, traveler, date))) {
                    result.get();
                }
            }
            assertThat(samples.bookingEvents(booking)).containsOnlyOnce("booking.cancelled.v1").hasSize(3);
            assertThat(samples.reserved(session)).isZero();
        }
    }

    private static Object quietly(Runnable action) {
        try {
            action.run();
        } catch (DomainException expected) {
            // The other one was first.
        }
        return null;
    }

    private UUID session(String policy, int places) {
        samples.activity(activity, provider, "PUBLISHED", PRICE, 1, 10, policy);
        return samples.session(activity, provider, places);
    }

    private UUID held(UUID session, String policy) {
        return bookings.create(customer, new CreateBookingRequest(session, 1, 0, "Amel Test", "+216 20 000 000", PRICE, policy, null, "ar", null, null), key()).id();
    }

    private UUID paid(UUID session, String policy) {
        UUID booking = held(session, policy);
        bookings.paymentSucceeded(UUID.randomUUID(), booking, "paid");
        return booking;
    }

    private JsonNode cancelledEvent(UUID booking) {
        JsonNode last = samples.events("booking.booking.v1", booking).getLast();
        assertThat(last.get("eventType").asString()).isEqualTo("booking.cancelled.v1");
        return last.get("payload");
    }

    private List<String> audited(UUID target) {
        return jdbc.sql("SELECT actor_id || ' ' || action || ' ' || detail FROM audit_log WHERE target_id = ?").param(target.toString())
                .query(String.class).list();
    }

    private static DomainException refused(Runnable action) {
        DomainException refused = catchThrowableOfType(DomainException.class, action::run);
        assertThat(refused).as("must be refused").isNotNull();
        return refused;
    }
}
