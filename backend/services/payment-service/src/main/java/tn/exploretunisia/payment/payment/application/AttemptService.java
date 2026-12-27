package tn.exploretunisia.payment.payment.application;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.task.TaskExecutor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tn.exploretunisia.commons.audit.AuditRecorder;
import tn.exploretunisia.commons.error.ResourceNotFoundException;
import tn.exploretunisia.commons.security.CurrentPrincipal;
import tn.exploretunisia.payment.payment.application.port.out.PaymentAttemptRepository;
import tn.exploretunisia.payment.payment.application.port.out.PaymentProvider;
import tn.exploretunisia.payment.payment.application.port.out.PaymentProvider.Message;
import tn.exploretunisia.payment.payment.application.port.out.PaymentProvider.State;
import tn.exploretunisia.payment.payment.application.port.out.PaymentProvider.Status;
import tn.exploretunisia.payment.payment.application.port.out.PaymentProvider.UnavailableException;
import tn.exploretunisia.payment.payment.application.port.out.PaymentRepository;
import tn.exploretunisia.payment.payment.application.port.out.PaymentWebhookEventRepository;
import tn.exploretunisia.payment.payment.domain.Payment;
import tn.exploretunisia.payment.payment.domain.Payment.PaymentStatus;
import tn.exploretunisia.payment.payment.domain.PaymentAttempt;
import tn.exploretunisia.payment.payment.domain.PaymentAttempt.AttemptStatus;
import tn.exploretunisia.payment.payment.domain.PaymentDomainException;
import tn.exploretunisia.payment.payment.domain.PaymentWebhookEvent;
import tn.exploretunisia.payment.payment.domain.PaymentWebhookEvent.ProcessingStatus;
import tn.exploretunisia.payment.payment.domain.Refund;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/**
 * Finds out what became of each attempt. There is one way only: ask the company. A message, the return of the
 * traveler, the clock and finance staff are only reasons to ask.
 */
@Service
public class AttemptService {

    private static final Logger log = LoggerFactory.getLogger(AttemptService.class);
    private static final Limit BATCH = Limit.of(50);
    /** Nobody ever had the link of an attempt without a reference, so a little patience is enough. */
    private static final Duration NEVER_STARTED = Duration.ofMinutes(10);
    /** The company should have closed its page long ago. */
    private static final Duration STAFF_AFTER = Duration.ofMinutes(30);
    private static final Duration GIVE_UP_AFTER = Duration.ofHours(24);
    private static final Duration ONCE_MORE = Duration.ofHours(1);
    /** Reloading the page does not ask the company each time. */
    private static final Duration BETWEEN_RELOADS = Duration.ofSeconds(3);

    private final PaymentRepository payments;
    private final PaymentAttemptRepository attempts;
    private final PaymentWebhookEventRepository messages;
    private final Providers providers;
    private final RefundService refunds;
    private final PaymentEvents events;
    private final PaymentLock locked;
    private final AuditRecorder audit;
    private final CurrentPrincipal principal;
    private final TaskExecutor executor;
    private final Clock clock;
    private final TransactionTemplate transaction;

    AttemptService(PaymentRepository payments, PaymentAttemptRepository attempts, PaymentWebhookEventRepository messages,
                   Providers providers, RefundService refunds, PaymentEvents events, PaymentLock locked, AuditRecorder audit, CurrentPrincipal principal,
                   @Qualifier("applicationTaskExecutor") TaskExecutor executor, Clock clock, PlatformTransactionManager transactions) {
        this.payments = payments;
        this.attempts = attempts;
        this.messages = messages;
        this.providers = providers;
        this.refunds = refunds;
        this.events = events;
        this.locked = locked;
        this.audit = audit;
        this.principal = principal;
        this.executor = executor;
        this.clock = clock;
        this.transaction = new TransactionTemplate(transactions);
    }

    /** Stores a signed message and returns at once; the question to the company follows in the background. */
    public void receive(String providerName, byte[] body, Map<String, String> headers) {
        PaymentProvider provider = providers.require();
        if (!provider.name().equals(providerName)) {
            throw new ResourceNotFoundException("Payment company", providerName);
        }
        Message message = provider.readMessage(body, headers);
        if (messages.existsByProviderAndEventId(providerName, message.eventId())) {
            return;
        }
        UUID attempt;
        try {
            attempt = transaction.execute(status -> store(providerName, message, body));
        } catch (DataIntegrityViolationException ex) {
            if (messages.existsByProviderAndEventId(providerName, message.eventId())) {
                return;
            }
            throw ex;
        }
        if (attempt != null) {
            // Should the program stop here, the job asks: the attempt is already marked as due.
            executor.execute(() -> quietly(attempt));
        }
    }

    private UUID store(String provider, Message message, byte[] body) {
        Instant now = Instant.now(clock);
        PaymentWebhookEvent row = PaymentWebhookEvent.received(provider, message.eventId(), message.type(),
                message.reference(), new String(body, StandardCharsets.UTF_8), now);
        messages.saveAndFlush(row);
        PaymentAttempt attempt = find(provider, message);
        if (attempt == null) {
            row.finish(ProcessingStatus.UNMATCHED, "No attempt with this reference", now);
            log.error("Stored message {} of {} belongs to no attempt of ours", row.getId(), provider);
            return null;
        }
        attempt.learnReference(message.reference());
        attempt.askNow(now);
        return attempt.getId();
    }

    private PaymentAttempt find(String provider, Message message) {
        UUID id = attempts.findId(provider, message.reference()).orElse(message.attemptId());
        UUID paymentId = id == null ? null : attempts.findPaymentId(id).orElse(null);
        if (paymentId == null) {
            return null;
        }
        payments.lock(paymentId);
        return attempts.findById(id)
                .filter(one -> one.getProvider().equals(provider))
                .filter(one -> one.getProviderReference() == null || one.getProviderReference().equals(message.reference()))
                .orElse(null);
    }

    public void checkDue() {
        Instant now = Instant.now(clock);
        providers.current().ifPresent(provider -> attempts.findDue(provider.name(), now, BATCH).forEach(this::quietly));
        String current = providers.current().map(PaymentProvider::name).orElse("");
        for (UUID id : attempts.findOrphans(current, now.minus(STAFF_AFTER), BATCH)) {
            try {
                locked.changeAttempt(id, (payment, attempt) -> {
                    if (attempt.getProviderReference() == null) {
                        attempt.end(AttemptStatus.EXPIRED, "NEVER_STARTED", now);
                    } else {
                        stillUnclear(payment, attempt);
                    }
                });
            } catch (RuntimeException ex) {
                log.error("Attempt {} of a former company could not be handled", id, ex);
            }
        }
    }

    /** The traveler is back on our site, which proves nothing, but is a good moment to ask. */
    public void travelerReturned(UUID paymentId, UUID customer) {
        Payment payment = payments.findById(paymentId).filter(one -> one.isOwnedBy(customer))
                .orElseThrow(() -> new ResourceNotFoundException("Payment", paymentId));
        Instant justNow = Instant.now(clock).minus(BETWEEN_RELOADS);
        attempts.findByPaymentIdOrderByCreatedAtDesc(payment.getId()).stream()
                .filter(one -> one.isUnresolved() || one.getStatus() == AttemptStatus.EXPIRED)
                .filter(one -> one.getProviderReference() != null)
                .filter(one -> one.getLastCheckedAt() == null || one.getLastCheckedAt().isBefore(justNow))
                .limit(2).map(PaymentAttempt::getId).forEach(this::quietly);
    }

    public void checkByStaff(UUID attemptId) {
        String current = providers.require().name();
        locked.changeAttempt(attemptId, (payment, attempt) -> {
            if (!attempt.getProvider().equals(current)) {
                throw new UnavailableException(attempt.getProvider() + " is not set up any more");
            }
            audit.record("PAYMENT_CHECKED", "PaymentAttempt", attemptId, null);
        });
        check(attemptId);
    }

    /** Finance checked with the company: no money to keep. If money comes after all, it still counts. */
    public void closeByStaff(UUID attemptId, String note) {
        locked.changeAttempt(attemptId, (payment, attempt) -> {
            if (payment.isOwnedBy(principal.userId())) {
                throw PaymentDomainException.own();
            }
            attempt.closeByStaff(Instant.now(clock));
            audit.record("PAYMENT_ATTEMPT_CLOSED", "PaymentAttempt", attemptId, note);
        });
    }

    void quietly(UUID attemptId) {
        try {
            check(attemptId);
        } catch (RuntimeException ex) {
            log.error("Attempt {} could not be checked", attemptId, ex);
        }
    }

    void check(UUID attemptId) {
        PaymentProvider provider = providers.require();
        String reference = locked.attempt(attemptId, (payment, attempt) -> question(attempt, provider));
        if (reference == null) {
            return;
        }
        Status answer;
        try {
            answer = provider.status(reference);
        } catch (RuntimeException ex) {
            log.warn("{} did not say what became of attempt {}: {}", provider.name(), attemptId, ex.toString());
            locked.changeAttempt(attemptId, this::stillUnclear);
            return;
        }
        locked.changeAttempt(attemptId, (payment, attempt) -> apply(payment, attempt, answer));
    }

    /** @return the reference to ask about, or null when there is nothing to ask */
    private String question(PaymentAttempt attempt, PaymentProvider provider) {
        Instant now = Instant.now(clock);
        if (attempt.getStatus() == AttemptStatus.SUCCEEDED || !attempt.getProvider().equals(provider.name())) {
            return null;
        }
        if (attempt.getProviderReference() == null) {
            if (now.isAfter(attempt.getExpiresAt().plus(NEVER_STARTED))) {
                attempt.end(AttemptStatus.EXPIRED, "NEVER_STARTED", now);
            } else {
                attempt.unknown(PaymentAttempt.NO_ANSWER, null, now);
            }
            return null;
        }
        attempt.asking(now);
        return attempt.getProviderReference();
    }

    private void apply(Payment payment, PaymentAttempt attempt, Status answer) {
        Instant now = Instant.now(clock);
        if (attempt.getStatus() == AttemptStatus.SUCCEEDED) {
            return;
        }
        if (answer.attemptId() != null && !answer.attemptId().equals(attempt.getId())) {
            doesNotMatch(payment, attempt, "the reference belongs to another attempt", now);
            return;
        }
        switch (answer.state()) {
            case PENDING -> stillUnclear(payment, attempt);
            case SUCCEEDED -> {
                boolean sameCurrency = answer.currency() == null || answer.currency().equalsIgnoreCase(payment.getCurrency());
                if (answer.amount() != payment.getAmount() || !sameCurrency) {
                    doesNotMatch(payment, attempt, "paid " + answer.amount() + " " + answer.currency(), now);
                    return;
                }
                attempt.end(AttemptStatus.SUCCEEDED, null, now);
                attempts.flush();
                if (payment.paidBy(attempt.getId(), now)) {
                    events.publish(PaymentEvents.SUCCEEDED, payment, (String) null, now);
                } else {
                    refunds.request(payment, attempt.getId(), Refund.Reason.PAID_TWICE);
                }
            }
            case FAILED, EXPIRED -> {
                if (!attempt.isUnresolved()) {
                    attempt.stopAsking();
                    return;
                }
                attempt.end(answer.state() == State.FAILED ? AttemptStatus.FAILED : AttemptStatus.EXPIRED, null, now);
                if (answer.state() == State.EXPIRED) {
                    attempt.askOnceMore(now.plus(ONCE_MORE));
                }
                if (answer.state() == State.FAILED && payment.getStatus() == PaymentStatus.PENDING) {
                    events.publish(PaymentEvents.FAILED, payment, (String) null, now);
                }
            }
        }
    }

    private void doesNotMatch(Payment payment, PaymentAttempt attempt, String why, Instant now) {
        boolean known = attempt.needsStaff();
        attempt.doesNotMatch(why, now);
        if (!known) {
            log.error("Attempt {} does not match what the company says", attempt.getId());
            events.publish(PaymentEvents.TO_CHECK, payment, PaymentAttempt.DOES_NOT_MATCH, now);
        }
    }

    private void stillUnclear(Payment payment, PaymentAttempt attempt) {
        Instant now = Instant.now(clock);
        boolean longAgo = now.isAfter(attempt.getExpiresAt().plus(GIVE_UP_AFTER));
        if (!attempt.isUnresolved()) {
            if (longAgo) {
                attempt.stopAsking();
            }
            return;
        }
        if (now.isBefore(attempt.getExpiresAt().plus(STAFF_AFTER))) {
            return;
        }
        if (!attempt.needsStaff()) {
            attempt.unknown(PaymentAttempt.NO_ANSWER, null, now);
            attempt.attention(now);
            log.error("Finance must look at attempt {}: the company gives no clear answer", attempt.getId());
            events.publish(PaymentEvents.TO_CHECK, payment, PaymentAttempt.NO_ANSWER, now);
        } else if (longAgo) {
            attempt.stopAsking();
        }
    }
}
