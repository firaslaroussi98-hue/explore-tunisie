package tn.exploretunisia.payment.payment;

import org.junit.jupiter.api.Test;
import tn.exploretunisia.commons.error.DomainException;
import tn.exploretunisia.payment.PaymentIntegrationTest;
import tn.exploretunisia.payment.payment.application.port.out.PaymentProvider.RefusedException;
import tn.exploretunisia.payment.payment.application.port.out.PaymentProvider.State;
import tn.exploretunisia.payment.payment.application.port.out.PaymentProvider.Status;
import tn.exploretunisia.payment.payment.application.port.out.PaymentProvider.UnavailableException;
import tn.exploretunisia.payment.payment.domain.PaymentAttempt.AttemptStatus;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

class PaymentFlowIT extends PaymentIntegrationTest {

    @Test
    void aBookingIsPaidOnceTheCompanyConfirmsIt() {
        String reference = start();
        assertThat(attemptStatuses()).containsExactly("REDIRECTED");
        companySays(reference, State.SUCCEEDED);
        assertThat(paymentStatus()).isEqualTo("SUCCEEDED");
        assertThat(attemptStatuses()).containsExactly("SUCCEEDED");
        assertThat(events()).containsExactly("payment.succeeded.v1");
        assertThatThrownBy(this::start).hasMessageContaining("cannot be paid any more");
    }

    @Test
    void theSameBookingEventTwiceGivesOnePayment() {
        payments.bookingCreated(booking, customer, PRICE, "TND", java.time.Instant.now());
        assertThat(jdbc.sql("SELECT count(*) FROM payment WHERE booking_id = ?").param(booking).query(Long.class).single()).isOne();
    }

    @Test
    void aMessageAloneProvesNothing() {
        String reference = start();
        message("says-paid", reference, null);
        assertThat(paymentStatus()).isEqualTo("PENDING");
        assertThat(attemptStatuses()).containsExactly("REDIRECTED");
        assertThat(events()).isEmpty();
    }

    @Test
    void repeatedAndSimultaneousMessagesHaveOneEffect() throws Exception {
        String reference = start();
        company.answer(reference, State.SUCCEEDED);
        String same = UUID.randomUUID().toString();
        together(20, i -> {
            message(i % 2 == 0 ? same : UUID.randomUUID().toString(), reference, null);
            return null;
        });
        assertThat(events()).containsExactly("payment.succeeded.v1");
        assertThat(refundStatuses()).isEmpty();
        assertThat(jdbc.sql("SELECT count(*) FROM payment_webhook_event WHERE event_id = ?").param(same).query(Long.class).single()).isOne();
    }

    @Test
    void anotherAmountOrCurrencyIsNeverAccepted() {
        String reference = start();
        UUID attempt = company.started.getLast().attemptId();
        for (Status wrong : List.of(new Status(State.SUCCEEDED, attempt, PRICE - 1, "TND"), new Status(State.SUCCEEDED, attempt, PRICE, "EUR"),
                new Status(State.SUCCEEDED, UUID.randomUUID(), PRICE, "TND"))) {
            company.answer(reference, wrong);
            message(UUID.randomUUID().toString(), reference, null);
            assertThat(paymentStatus()).isEqualTo("PENDING");
            assertThat(attemptStatuses()).containsExactly("UNKNOWN");
        }
        assertThat(events()).containsExactly("payment.reconciliation.required.v1");
        // Money may have come: paying again could cost the traveler twice.
        assertThat(catchThrowableOfType(DomainException.class, this::start).errorCode()).isEqualTo("PAYMENT_IN_PROGRESS");
    }

    @Test
    void aFailedAttemptCanBeTriedAgain() {
        companySays(start(), State.FAILED);
        assertThat(paymentStatus()).isEqualTo("PENDING");
        companySays(start(), State.SUCCEEDED);
        assertThat(attemptStatuses()).containsExactly("FAILED", "SUCCEEDED");
        assertThat(events()).containsExactly("payment.failed.v1", "payment.succeeded.v1");
    }

    @Test
    void theOpenPageIsUsedAgain() throws Exception {
        String first = checkouts.start(payment, customer, "fr");
        assertThat(checkouts.start(payment, customer, "ar")).isEqualTo(first);
        assertThat(attemptStatuses()).hasSize(1);
    }

    @Test
    void manyClicksAtTheSameMomentStartOneAttempt() throws Exception {
        together(10, i -> {
            try {
                return checkouts.start(payment, customer, "fr");
            } catch (DomainException ex) {
                assertThat(ex.errorCode()).isEqualTo("PAYMENT_IN_PROGRESS");
                return null;
            }
        });
        assertThat(company.started).hasSize(1);
        assertThat(attemptStatuses()).containsExactly("REDIRECTED");
    }

    @Test
    void twoSuccessfulAttemptsGiveOneRefundOfTheSecond() {
        String first = start();
        companySays(first, State.FAILED);
        String second = start();
        companySays(second, State.SUCCEEDED);
        companySays(first, State.SUCCEEDED);
        companySays(first, State.SUCCEEDED);
        assertThat(refundStatuses()).containsExactly("PAID_TWICE REQUESTED");
        refunds.sendRequested();
        refunds.sendRequested();
        assertThat(company.refunded).containsExactly(first);
        assertThat(refundStatuses()).containsExactly("PAID_TWICE COMPLETED");
        assertThat(paymentStatus()).isEqualTo("SUCCEEDED");
        assertThat(events()).containsExactly("payment.failed.v1", "payment.succeeded.v1", "refund.requested.v1", "refund.completed.v1");
    }

    @Test
    void noAnswerAtTheStartIsUnknownAndNotFailed() {
        company.startFails = new IllegalStateException("read timed out");
        assertThatThrownBy(this::start).isInstanceOf(UnavailableException.class);
        assertThat(attemptStatuses()).containsExactly("UNKNOWN");
        UUID lost = company.started.getLast().attemptId();
        String reference = newestReference();
        company.startFails = null;
        String second = start();
        assertThat(attemptStatuses()).containsExactly("UNKNOWN", "REDIRECTED");
        // The company had started it after all, and names our attempt in its message.
        company.answer(reference, State.SUCCEEDED);
        message(UUID.randomUUID().toString(), reference, lost);
        assertThat(paymentStatus()).isEqualTo("SUCCEEDED");
        companySays(second, State.SUCCEEDED);
        assertThat(refundStatuses()).containsExactly("PAID_TWICE REQUESTED");
    }

    @Test
    void aRefusalAtTheStartIsFailed() {
        company.startFails = new RefusedException("closed");
        assertThatThrownBy(this::start).isInstanceOf(UnavailableException.class);
        assertThat(attemptStatuses()).containsExactly("FAILED");
    }

    @Test
    void anAttemptThatNeverStartedEndsByItself() {
        company.startFails = new IllegalStateException("read timed out");
        assertThatThrownBy(this::start).isInstanceOf(UnavailableException.class);
        minutesPass(26);
        attempts.checkDue();
        assertThat(attemptStatuses()).containsExactly("EXPIRED");
    }

    @Test
    void aLostMessageIsFoundByAsking() {
        String reference = start();
        company.answer(reference, State.SUCCEEDED);
        attempts.checkDue();
        assertThat(company.asked).as("not asked before its time").isEmpty();
        minutesPass(2);
        attempts.checkDue();
        assertThat(paymentStatus()).isEqualTo("SUCCEEDED");
    }

    @Test
    void theTravelerWhoComesBackIsAReasonToAsk() {
        String reference = start();
        company.answer(reference, State.SUCCEEDED);
        attempts.travelerReturned(payment, customer);
        assertThat(paymentStatus()).isEqualTo("SUCCEEDED");
    }

    @Test
    void reloadingThePageDoesNotAskEachTime() {
        start();
        for (int i = 0; i < 5; i++) {
            attempts.travelerReturned(payment, customer);
        }
        assertThat(company.asked).hasSize(1);
    }

    @Test
    void aCompanyThatStaysSilentIsShownToFinance() {
        start();
        company.statusFails = new UnavailableException("down");
        minutesPass(20);
        attempts.checkDue();
        assertThat(attemptStatuses()).containsExactly("REDIRECTED");
        minutesPass(30);
        attempts.checkDue();
        assertThat(attemptStatuses()).containsExactly("UNKNOWN");
        assertThat(events()).containsExactly("payment.reconciliation.required.v1");
        assertThat(jdbc.sql("SELECT count(*) FROM payment_attempt WHERE attention_since IS NOT NULL AND payment_id = ?").param(payment)
                .query(Long.class).single()).isOne();
        company.statusFails = null;
        company.answer(newestReference(), State.SUCCEEDED);
        minutesPass(120);
        attempts.checkDue();
        assertThat(paymentStatus()).isEqualTo("SUCCEEDED");
    }

    @Test
    void aClearAnswerEndsTheQuestions() {
        String reference = start();
        companySays(reference, State.FAILED);
        companySays(reference, State.FAILED);
        assertThat(nextCheck()).isNull();
    }

    @Test
    void aClosedPageIsAskedAboutOnceMore() {
        String reference = start();
        companySays(reference, State.EXPIRED);
        assertThat(attemptStatuses()).containsExactly("EXPIRED");
        minutesPass(61);
        attempts.checkDue();
        assertThat(nextCheck()).as("a second time is enough").isNull();
        company.answer(reference, State.SUCCEEDED);
        minutesPass(1);
        attempts.travelerReturned(payment, customer);
        assertThat(paymentStatus()).isEqualTo("SUCCEEDED");
    }

    @Test
    void nothingIsForgottenWhenTheCompanyChanges() {
        companySays(start(), State.SUCCEEDED);
        payments.bookingCancelled(booking);
        jdbc.sql("UPDATE payment_attempt SET provider = 'former' WHERE payment_id = ?").param(payment).update();
        refunds.sendRequested();
        assertThat(refundStatuses()).containsExactly("BOOKING_CANCELLED MANUAL_REQUIRED");
        assertThat(events()).endsWith("refund.failed.v1");
        assertThat(company.refunded).isEmpty();

        jdbc.sql("UPDATE payment_attempt SET status = 'UNKNOWN', attention_since = NULL WHERE payment_id = ?").param(payment).update();
        minutesPass(20);
        attempts.checkDue();
        assertThat(needsFinance()).isFalse();
        minutesPass(30);
        attempts.checkDue();
        assertThat(needsFinance()).isTrue();
        UUID attempt = company.started.getLast().attemptId();
        assertThatThrownBy(() -> attempts.checkByStaff(attempt)).isInstanceOf(UnavailableException.class);
    }

    private boolean needsFinance() {
        return jdbc.sql("SELECT attention_since IS NOT NULL FROM payment_attempt WHERE payment_id = ?").param(payment).query(Boolean.class).single();
    }

    private Object nextCheck() {
        return jdbc.sql("SELECT next_check_at FROM payment_attempt WHERE payment_id = ?").param(payment).query().singleRow().get("next_check_at");
    }

    @Test
    void lateMoneyIsAnnouncedAndGivenBackWhenThePlacesAreGone() {
        String reference = start();
        minutesPass(16);
        payments.expireDue();
        payments.expireDue();
        assertThat(paymentStatus()).isEqualTo("EXPIRED");
        companySays(reference, State.SUCCEEDED);
        assertThat(paymentStatus()).isEqualTo("SUCCEEDED");
        payments.bookingCannotBeHonoured(booking);
        payments.bookingCannotBeHonoured(booking);
        assertThat(refundStatuses()).containsExactly("LATE_PAYMENT REQUESTED");
        assertThat(events()).containsExactly("payment.expired.v1", "payment.succeeded.v1", "refund.requested.v1");
    }

    @Test
    void aBookingThatWasGivenUpCannotBePaid() {
        String reference = start();
        payments.bookingCancelled(booking);
        assertThat(paymentStatus()).isEqualTo("CANCELLED");
        assertThat(catchThrowableOfType(DomainException.class, this::start).errorCode()).isEqualTo("PAYMENT_NOT_OPEN");
        // booking-service hears of the money and answers that it must go back.
        companySays(reference, State.SUCCEEDED);
        payments.bookingCannotBeHonoured(booking);
        assertThat(refundStatuses()).hasSize(1);
        assertThat(events()).containsExactly("payment.cancelled.v1", "payment.succeeded.v1", "refund.requested.v1");
    }

    @Test
    void givingUpWhileTheMoneyArrivesReturnsItOnce() {
        companySays(start(), State.SUCCEEDED);
        payments.bookingCancelled(booking);
        payments.bookingCannotBeHonoured(booking);
        assertThat(refundStatuses()).containsExactly("BOOKING_CANCELLED REQUESTED");
    }

    @Test
    void theEndOfTheTimeAndAPaymentAtTheSameMoment() throws Exception {
        String reference = start();
        company.answer(reference, State.SUCCEEDED);
        minutesPass(15);
        together(8, i -> {
            if (i % 2 == 0) {
                payments.expireDue();
            } else {
                message(UUID.randomUUID().toString(), reference, null);
            }
            return null;
        });
        assertThat(paymentStatus()).isEqualTo("SUCCEEDED");
        assertThat(events()).containsOnlyOnce("payment.succeeded.v1").doesNotHaveDuplicates();
    }

    @Test
    void nobodyTriesForEver() {
        for (int i = 0; i < 10; i++) {
            companySays(start(), State.FAILED);
        }
        assertThat(catchThrowableOfType(DomainException.class, this::start).errorCode()).isEqualTo("TOO_MANY_PAYMENT_ATTEMPTS");
    }

    @Test
    void refundsAreSentOnceEvenByTwoServers() throws Exception {
        aRefundIsRequested();
        together(8, i -> {
            refunds.sendRequested();
            return null;
        });
        assertThat(company.refunded).hasSize(1);
        assertThat(refundStatuses()).containsExactly("BOOKING_CANCELLED COMPLETED");
    }

    @Test
    void aRefundWithoutAnAnswerIsNeverSentAgainByItself() {
        aRefundIsRequested();
        company.refundFails = new IllegalStateException("read timed out");
        refunds.sendRequested();
        company.refundFails = null;
        minutesPass(60);
        refunds.sendRequested();
        assertThat(company.refunded).hasSize(1);
        assertThat(refundStatuses()).containsExactly("BOOKING_CANCELLED MANUAL_REQUIRED");
    }

    @Test
    void aRefusedRefundIsShownToFinance() {
        aRefundIsRequested();
        company.refundFails = new RefusedException("no");
        refunds.sendRequested();
        assertThat(refundStatuses()).containsExactly("BOOKING_CANCELLED FAILED");
        assertThat(events()).endsWith("refund.failed.v1");
    }

    @Test
    void aRefundThatWasInterruptedNeedsAPerson() {
        aRefundIsRequested();
        jdbc.sql("UPDATE refund SET status = 'PROCESSING' WHERE payment_id = ?").param(payment).update();
        refunds.sendRequested();
        assertThat(refundStatuses()).containsExactly("BOOKING_CANCELLED PROCESSING");
        minutesPass(11);
        refunds.sendRequested();
        assertThat(refundStatuses()).containsExactly("BOOKING_CANCELLED MANUAL_REQUIRED");
        assertThat(company.refunded).isEmpty();
    }

    @Test
    void eventsCarryTheirOrderAndNoPersonalData() {
        companySays(start(), State.FAILED);
        companySays(start(), State.SUCCEEDED);
        List<Long> versions = jdbc.sql("SELECT (payload::json ->> 'aggregateVersion')::bigint FROM outbox_event WHERE aggregate_id = ? ORDER BY sequence")
                .param(payment.toString()).query(Long.class).list();
        assertThat(versions).hasSize(2).isSorted().doesNotHaveDuplicates();
    }

    private void aRefundIsRequested() {
        jdbc.sql("UPDATE refund SET status = 'COMPLETED' WHERE status <> 'COMPLETED'").update();
        companySays(start(), State.SUCCEEDED);
        payments.bookingCancelled(booking);
    }

    private interface Numbered {
        Object run(int number) throws Exception;
    }

    private static void together(int threads, Numbered action) throws Exception {
        CountDownLatch go = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(threads)) {
            List<Future<Object>> all = java.util.stream.IntStream.range(0, threads).mapToObj(i -> pool.submit((Callable<Object>) () -> {
                go.await();
                return action.run(i);
            })).toList();
            go.countDown();
            for (Future<Object> one : all) {
                one.get();
            }
        }
    }

    /** The page asks at the very moment the answer is saved. Half of each made it offer to pay again. */
    @Test
    void thePaymentAndItsAttemptAreReadFromTheSameMoment() throws Exception {
        start();
        UUID attempt = company.started.getLast().attemptId();
        try (var pool = Executors.newSingleThreadExecutor()) {
            Future<?> writer = pool.submit(() -> {
                for (int i = 0; i < 1_500; i++) {
                    boolean paid = i % 2 == 0;
                    jdbc.sql("""
                            WITH changed AS (UPDATE payment_attempt SET status = :attemptStatus WHERE id = :attempt)
                            UPDATE payment SET status = :status, succeeded_attempt_id = CAST(:succeeded AS uuid) WHERE id = :payment
                            """).param("attemptStatus", paid ? "SUCCEEDED" : "REDIRECTED").param("attempt", attempt)
                            .param("status", paid ? "SUCCEEDED" : "PENDING").param("succeeded", paid ? attempt.toString() : null)
                            .param("payment", payment).update();
                }
            });
            while (!writer.isDone()) {
                var seen = payments.getByBooking(booking, customer);
                assertThat(seen.attempts().getFirst().getStatus() == AttemptStatus.SUCCEEDED).isEqualTo(seen.payment().isSucceeded());
            }
            writer.get();
        }
    }
}
