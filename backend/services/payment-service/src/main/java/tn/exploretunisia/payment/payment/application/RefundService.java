package tn.exploretunisia.payment.payment.application;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tn.exploretunisia.commons.audit.AuditRecorder;
import tn.exploretunisia.commons.security.CurrentPrincipal;
import tn.exploretunisia.payment.payment.application.port.out.PaymentAttemptRepository;
import tn.exploretunisia.payment.payment.application.port.out.PaymentProvider;
import tn.exploretunisia.payment.payment.application.port.out.PaymentProvider.RefusedException;
import tn.exploretunisia.payment.payment.application.port.out.RefundRepository;
import tn.exploretunisia.payment.payment.domain.Payment;
import tn.exploretunisia.payment.payment.domain.PaymentAttempt;
import tn.exploretunisia.payment.payment.domain.PaymentDomainException;
import tn.exploretunisia.payment.payment.domain.Refund;
import tn.exploretunisia.payment.payment.domain.Refund.RefundStatus;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

/**
 * Gives money back by itself: late and double payments in full, a cancelled booking as its rules say. A refund is marked as sent before the company
 * hears of it, and is never sent again by the program: only a person who checked may do that.
 */
@Service
public class RefundService {

    private static final Logger log = LoggerFactory.getLogger(RefundService.class);
    private static final Limit BATCH = Limit.of(50);
    /** Far longer than any call lasts: the program was stopped after sending. */
    private static final Duration LOST = Duration.ofMinutes(10);

    private static final Duration NO_COMPANY = Duration.ofMinutes(30);

    private record Order(String reference, long amount, String currency) {
    }

    private final RefundRepository refunds;
    private final PaymentAttemptRepository attempts;
    private final Providers providers;
    private final PaymentEvents events;
    private final PaymentLock locked;
    private final AuditRecorder audit;
    private final CurrentPrincipal principal;
    private final Clock clock;

    RefundService(RefundRepository refunds, PaymentAttemptRepository attempts, Providers providers, PaymentEvents events,
                  PaymentLock locked, AuditRecorder audit, CurrentPrincipal principal, Clock clock) {
        this.refunds = refunds;
        this.attempts = attempts;
        this.providers = providers;
        this.events = events;
        this.locked = locked;
        this.audit = audit;
        this.principal = principal;
        this.clock = clock;
    }

    /** The caller has locked the payment. Asking twice for the same attempt changes nothing. */
    @Transactional(propagation = Propagation.MANDATORY)
    void request(Payment payment, UUID attemptId, Refund.Reason reason) {
        request(payment, attemptId, reason, payment.getAmount());
    }

    @Transactional(propagation = Propagation.MANDATORY)
    void request(Payment payment, UUID attemptId, Refund.Reason reason, long amount) {
        if (refunds.existsByAttemptId(attemptId)) {
            return;
        }
        Instant now = Instant.now(clock);
        Refund refund = refunds.save(Refund.of(payment, attemptId, reason, amount, now));
        events.publish(PaymentEvents.REFUND_REQUESTED, payment, refund, now);
    }

    public void sendRequested() {
        Instant now = Instant.now(clock);
        for (UUID id : refunds.findIds(RefundStatus.PROCESSING, now.minus(LOST), BATCH)) {
            quietly(id, () -> outcome(id, RefundStatus.MANUAL_REQUIRED, null));
        }
        PaymentProvider provider = providers.current().orElse(null);
        // Without a company, nothing can be sent. A short break is no reason to disturb anybody.
        for (UUID id : refunds.findIds(RefundStatus.REQUESTED, provider == null ? now.minus(NO_COMPANY) : now, BATCH)) {
            quietly(id, () -> send(id, provider));
        }
    }

    private void send(UUID id, PaymentProvider provider) {
        Order order = locked.refund(id, (payment, refund) -> {
            PaymentAttempt attempt = attempts.findById(refund.getAttemptId()).orElseThrow();
            if (refund.getStatus() != RefundStatus.REQUESTED) {
                return null;
            }
            Instant now = Instant.now(clock);
            refund.become(RefundStatus.PROCESSING, now);
            if (provider == null || !attempt.getProvider().equals(provider.name())) {
                log.error("Refund {} belongs to {}, which is not set up any more", id, attempt.getProvider());
                refund.become(RefundStatus.MANUAL_REQUIRED, now);
                events.publish(PaymentEvents.REFUND_FAILED, payment, refund, now);
                return null;
            }
            if (refund.getAmount() != payment.getAmount() && !provider.refundsInPart()) {
                log.info("Refund {} is a part of the payment, which {} cannot return: finance does it", id, provider.name());
                refund.needsHand(now);
                events.publish(PaymentEvents.REFUND_FAILED, payment, refund, now);
                return null;
            }
            return new Order(attempt.getProviderReference(), refund.getAmount(), refund.getCurrency());
        });
        if (order == null) {
            return;
        }
        String reference;
        try {
            reference = provider.refund(order.reference(), id, order.amount(), order.currency());
        } catch (RefusedException ex) {
            log.error("Refund {} was refused: {}", id, ex.getMessage());
            outcome(id, RefundStatus.FAILED, null);
            return;
        } catch (RuntimeException ex) {
            // The company may have sent the money before the connection broke.
            log.error("The outcome of refund {} is unknown", id, ex);
            outcome(id, RefundStatus.MANUAL_REQUIRED, null);
            return;
        }
        outcome(id, RefundStatus.COMPLETED, reference);
    }

    private void outcome(UUID id, RefundStatus status, String reference) {
        locked.refund(id, (payment, refund) -> {
            Instant now = Instant.now(clock);
            if (status == RefundStatus.COMPLETED) {
                refund.complete(reference, now);
            } else {
                refund.become(status, now);
            }
            events.publish(status == RefundStatus.COMPLETED ? PaymentEvents.REFUND_COMPLETED : PaymentEvents.REFUND_FAILED,
                    payment, refund, now);
            return null;
        });
    }

    /** Finance checked with the company that the money was not sent. */
    public void sendAgain(UUID id) {
        locked.refund(id, (payment, refund) -> {
            Instant now = Instant.now(clock);
            requireOthers(payment);
            audit.record("REFUND_SENT_AGAIN", "Refund", id, "was " + refund.getStatus());
            refund.sendAgain(now);
            events.publish(PaymentEvents.REFUND_REQUESTED, payment, refund, now);
            return null;
        });
    }

    /** Finance saw that the money went back, or sent it another way. */
    public void completeByHand(UUID id, String note) {
        locked.refund(id, (payment, refund) -> {
            Instant now = Instant.now(clock);
            requireOthers(payment);
            audit.record("REFUND_COMPLETED_BY_HAND", "Refund", id, note);
            refund.complete(null, now);
            events.publish(PaymentEvents.REFUND_COMPLETED, payment, refund, now);
            return null;
        });
    }

    private void requireOthers(Payment payment) {
        if (payment.isOwnedBy(principal.userId())) {
            throw PaymentDomainException.own();
        }
    }

    private static void quietly(UUID id, Runnable action) {
        try {
            action.run();
        } catch (RuntimeException ex) {
            log.error("Refund {} could not be handled", id, ex);
        }
    }
}
