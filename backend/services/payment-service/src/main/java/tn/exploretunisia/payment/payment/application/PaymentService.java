package tn.exploretunisia.payment.payment.application;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import tn.exploretunisia.commons.audit.AuditRecorder;
import tn.exploretunisia.commons.event.EventEnvelope;
import tn.exploretunisia.commons.web.CorrelationIdFilter;
import tn.exploretunisia.payment.payment.application.port.out.PaymentAttemptRepository;
import tn.exploretunisia.payment.payment.application.port.out.PaymentRepository;
import tn.exploretunisia.payment.payment.application.port.out.PaymentWebhookEventRepository;
import tn.exploretunisia.payment.payment.application.port.out.RefundRepository;
import tn.exploretunisia.payment.payment.application.port.out.PaymentGateway;
import tn.exploretunisia.payment.payment.application.port.out.PaymentGateway.WebhookEventType;
import tn.exploretunisia.payment.payment.domain.Payment;
import tn.exploretunisia.payment.payment.domain.Payment.PaymentStatus;
import tn.exploretunisia.payment.payment.domain.PaymentAttempt;
import tn.exploretunisia.payment.payment.domain.PaymentDomainException;
import tn.exploretunisia.payment.payment.domain.PaymentWebhookEvent;
import tn.exploretunisia.payment.payment.domain.Refund;
import tn.exploretunisia.payment.payment.domain.Refund.RefundStatus;
import tn.exploretunisia.commons.error.ResourceNotFoundException;
import tn.exploretunisia.payment.payment.application.port.out.DomainEventPublisher;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.slf4j.MDC.get;

@Service
public class PaymentService {

    private static final Logger log = LoggerFactory.getLogger(PaymentService.class);
    private static final String AGGREGATE_TYPE = "Payment";
    private static final String REFUND_AGGREGATE_TYPE = "Refund";
    private static final int EXPIRY_BATCH = 100;

    private final PaymentRepository payments;
    private final PaymentAttemptRepository attempts;
    private final RefundRepository refunds;
    private final PaymentWebhookEventRepository webhooks;
    private final DomainEventPublisher outbox;
    private final AuditRecorder audit;
    private final Clock clock;
    private final TransactionTemplate tx;

    public PaymentService(PaymentRepository payments,
                          PaymentAttemptRepository attempts,
                          RefundRepository refunds,
                          PaymentWebhookEventRepository webhooks,
                          DomainEventPublisher outbox,
                          AuditRecorder audit,
                          Clock clock,
                          PlatformTransactionManager transactionManager) {
        this.payments = payments;
        this.attempts = attempts;
        this.refunds = refunds;
        this.webhooks = webhooks;
        this.outbox = outbox;
        this.audit = audit;
        this.clock = clock;
        this.tx = new TransactionTemplate(transactionManager);
    }

    /**
     * Idempotent creation from {@code booking.created.v1}. The unique booking_id constraint is
     * the final arbiter under concurrent delivery.
     */
    public void onBookingCreated(UUID bookingId, UUID customerId, long amount, String currency,
                                 Instant holdExpiresAt) {
        try {
            tx.executeWithoutResult(status -> {
                if (payments.existsByBookingId(bookingId)) {
                    return;
                }
                payments.save(Payment.createForBooking(bookingId, customerId, amount, currency,
                        "none", "booking:" + bookingId, holdExpiresAt, Instant.now(clock)));
            });
        } catch (DataIntegrityViolationException ex) {
            log.debug("Payment already exists for booking {} (duplicate booking.created event)", bookingId);
        }
    }

    @Transactional(readOnly = true)
    public Payment getForCustomer(UUID paymentId, UUID customerId) {
        Payment payment = require(paymentId);
        requireOwner(payment, customerId);
        return payment;
    }

    @Transactional(readOnly = true)
    public Payment getByBookingForCustomer(UUID bookingId, UUID customerId) {
        Payment payment = payments.findByBookingId(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment", bookingId));
        requireOwner(payment, customerId);
        return payment;
    }

    @Transactional(readOnly = true)
    public List<Refund> getRefundsForCustomer(UUID bookingId, UUID customerId) {
        Payment payment = getByBookingForCustomer(bookingId, customerId);
        return refunds.findByPaymentIdOrderByRequestedAtDesc(payment.getId());
    }

    /**
     * Starts a provider checkout. The external call is deliberately made outside a database
     * transaction; only validation and the final state change are transactional.
     */
    public Payment startCheckout(UUID paymentId, UUID customerId, String returnUrl, PaymentGateway gateway) {
        Instant now = Instant.now(clock);
        Payment snapshot = tx.execute(status -> {
            Payment payment = require(paymentId);
            requireOwner(payment, customerId);
            if (!payment.isPending()) {
                throw new PaymentDomainException("Payment is not awaiting checkout: " + payment.getStatus());
            }
            if (payment.getExpiresAt() != null && payment.getExpiresAt().isBefore(now)) {
                payment.markExpired(now);
                payments.save(payment);
                throw new PaymentDomainException("Payment hold has expired");
            }
            return payment;
        });
        if (snapshot == null) {
            throw new IllegalStateException("Payment disappeared during checkout");
        }

        PaymentGateway.CheckoutSession session;
        try {
            session = gateway.createCheckout(new PaymentGateway.CheckoutRequest(
                    snapshot.getId(), snapshot.getBookingId(), snapshot.getAmount(), snapshot.getCurrency(),
                    returnUrl, "checkout:" + snapshot.getId()));
        } catch (RuntimeException ex) {
            tx.executeWithoutResult(status -> attempts.save(PaymentAttempt.failed(
                    snapshot.getId(), gateway.providerName(), "PROVIDER_ERROR",
                    truncate(ex.getMessage()), Instant.now(clock))));
            throw ex;
        }

        tx.executeWithoutResult(status -> {
            Payment payment = require(paymentId);
            payment.attachCheckout(gateway.providerName(), session.providerReference(),
                    session.checkoutUrl(), session.expiresAt(), Instant.now(clock));
            payments.save(payment);
            attempts.save(PaymentAttempt.initiated(paymentId, gateway.providerName(),
                    session.providerReference(), Instant.now(clock)));
        });
        return getForCustomer(paymentId, customerId);
    }

    /**
     * Verifies the provider signature, then applies the event in a transaction. Duplicate
     * provider events are ignored. State conflicts are recorded and surfaced as a
     * reconciliation requirement instead of being silently swallowed.
     */
    public WebhookResult handleWebhook(String provider, PaymentGateway gateway, String rawBody,
                                       Map<String, String> headers) {
        PaymentGateway.VerifiedWebhookEvent event = gateway.verifyWebhook(rawBody, headers);
        return tx.execute(status -> applyWebhook(provider, event, rawBody));
    }

    private WebhookResult applyWebhook(String provider, PaymentGateway.VerifiedWebhookEvent event, String rawBody) {
        Instant now = Instant.now(clock);

        // Lock the payment first: concurrent deliveries of the same webhook serialize here,
        // so the duplicate check below is race-free for a given payment.
        Payment payment = payments.lockByProviderAndProviderReference(provider, event.providerReference())
                .orElse(null);
        if (payment == null) {
            if (webhooks.existsByProviderAndEventId(provider, event.eventId())) {
                return new WebhookResult(WebhookResult.Outcome.DUPLICATE, null);
            }
            PaymentWebhookEvent unmatched = PaymentWebhookEvent.received(provider, event.eventId(),
                    event.type().name(), event.providerReference(), truncatePayload(rawBody), now);
            unmatched.finish(PaymentWebhookEvent.ProcessingStatus.UNMATCHED,
                    "No payment for provider reference", now);
            webhooks.save(unmatched);
            log.warn("Webhook {} references unknown payment {}", event.eventId(), event.providerReference());
            return new WebhookResult(WebhookResult.Outcome.UNMATCHED, null);
        }
        if (webhooks.existsByProviderAndEventId(provider, event.eventId())) {
            return new WebhookResult(WebhookResult.Outcome.DUPLICATE, payment.getId());
        }

        PaymentWebhookEvent record = PaymentWebhookEvent.received(provider, event.eventId(),
                event.type().name(), event.providerReference(), truncatePayload(rawBody), now);

        if ((event.type() == WebhookEventType.PAYMENT_SUCCEEDED || event.type() == WebhookEventType.PAYMENT_FAILED)
                && !amountMatches(payment, event)) {
            record.finish(PaymentWebhookEvent.ProcessingStatus.REJECTED,
                    "Amount or currency mismatch", now);
            webhooks.save(record);
            publishReconciliation(payment, "AMOUNT_MISMATCH");
            log.error("Webhook amount mismatch for payment {}", payment.getId());
            return new WebhookResult(WebhookResult.Outcome.REJECTED, payment.getId());
        }

        try {
            switch (event.type()) {
                case PAYMENT_SUCCEEDED -> {
                    boolean repeated = payment.isSucceeded();
                    payment.markSucceeded(event.providerReference(), now);
                    if (!repeated) {
                        payments.save(payment);
                        publishPayment("payment.succeeded.v1", payment);
                    }
                }
                case PAYMENT_FAILED -> {
                    boolean repeated = payment.getStatus() == PaymentStatus.FAILED;
                    payment.markFailed(now);
                    if (!repeated) {
                        payments.save(payment);
                        publishPayment("payment.failed.v1", payment);
                    }
                }
                default -> {
                    record.finish(PaymentWebhookEvent.ProcessingStatus.UNMATCHED,
                            "Unsupported event type in this endpoint", now);
                    webhooks.save(record);
                    return new WebhookResult(WebhookResult.Outcome.UNMATCHED, payment.getId());
                }
            }
            record.finish(PaymentWebhookEvent.ProcessingStatus.PROCESSED, null, now);
            webhooks.save(record);
            return new WebhookResult(WebhookResult.Outcome.PROCESSED, payment.getId());
        } catch (PaymentDomainException ex) {
            record.finish(PaymentWebhookEvent.ProcessingStatus.FAILED, ex.getMessage(), now);
            webhooks.save(record);
            publishReconciliation(payment, "STATE_CONFLICT:" + payment.getStatus());
            log.error("Webhook could not be applied to payment {}: {}", payment.getId(), ex.getMessage());
            return new WebhookResult(WebhookResult.Outcome.CONFLICT, payment.getId());
        }
    }

    /**
     * Creates a refund request when a booking with a successful payment is cancelled. The
     * idempotency key makes duplicate {@code booking.cancelled.v1} events harmless.
     */
    @Transactional
    public void onBookingCancelled(UUID bookingId, String reason) {
        requestRefundForBooking(bookingId, reason, "system:booking.cancelled");
    }

    /**
     * A verified payment arrived after the booking could no longer be confirmed. The money
     * must be returned even though there is no active booking to cancel.
     */
    @Transactional
    public void onBookingRefundRequired(UUID bookingId, String reason) {
        requestRefundForBooking(bookingId, reason, "system:booking.refund-required");
    }

    private void requestRefundForBooking(UUID bookingId, String reason, String requestedBy) {
        Payment payment = payments.findByBookingId(bookingId).orElse(null);
        if (payment == null || !payment.isSucceeded()) {
            return;
        }
        // One refund per booking regardless of whether cancellation or late payment
        // triggered it; duplicate events are therefore harmless.
        String idempotencyKey = "booking-refund:" + bookingId;
        if (refunds.findByIdempotencyKey(idempotencyKey).isPresent()
                || refunds.existsByPaymentIdAndStatusIn(payment.getId(),
                List.of(RefundStatus.REQUESTED, RefundStatus.PROCESSING, RefundStatus.COMPLETED))) {
            return;
        }
        Instant now = Instant.now(clock);
        Refund refund = Refund.request(payment.getId(), payment.getAmount(), payment.getCurrency(),
                reason, requestedBy, idempotencyKey, now);
        refunds.save(refund);
        publishRefund("refund.requested.v1", refund);
    }

    @Transactional(readOnly = true)
    public List<Refund> getRefundsByStatus(RefundStatus status) {
        return refunds.findByStatusOrderByRequestedAtAsc(status);
    }

    @Transactional(readOnly = true)
    public Refund getRefundForCustomer(UUID refundId, UUID customerId) {
        Refund refund = getRefund(refundId);
        requireOwner(require(refund.getPaymentId()), customerId);
        return refund;
    }

    @Transactional(readOnly = true)
    public Refund getRefund(UUID refundId) {
        return refunds.findById(refundId)
                .orElseThrow(() -> new ResourceNotFoundException("Refund", refundId));
    }

    /**
     * Processes a refund through the provider, outside a transaction. Only the caller that moves
     * it from REQUESTED to PROCESSING contacts the provider, so money is never sent twice.
     */
    public Refund processRefund(UUID refundId, PaymentGateway gateway) {
        Refund snapshot = tx.execute(status -> {
            Refund refund = getRefund(refundId);
            if (refund.getStatus() == RefundStatus.COMPLETED || refund.getStatus() == RefundStatus.FAILED) {
                return refund;
            }
            if (refund.getStatus() == RefundStatus.PROCESSING) {
                throw new PaymentDomainException("REFUND_IN_PROGRESS", "This refund was already sent to the provider");
            }
            Payment payment = payments.findById(refund.getPaymentId())
                    .orElseThrow(() -> new ResourceNotFoundException("Payment", refund.getPaymentId()));
            if (payment.getProviderReference() == null) {
                throw new PaymentDomainException("Payment has no provider reference");
            }
            refund.startProcessing(Instant.now(clock));
            refunds.save(refund);
            audit.record("REFUND_SENT", REFUND_AGGREGATE_TYPE, refundId, null);
            return refund;
        });
        if (snapshot == null || snapshot.getStatus() == RefundStatus.COMPLETED
                || snapshot.getStatus() == RefundStatus.FAILED) {
            return snapshot;
        }

        Payment payment = payments.findById(snapshot.getPaymentId())
                .orElseThrow(() -> new ResourceNotFoundException("Payment", snapshot.getPaymentId()));

        PaymentGateway.RefundOutcome outcome;
        try {
            outcome = gateway.refund(new PaymentGateway.RefundInstruction(
                    snapshot.getId(), payment.getProviderReference(), snapshot.getAmount(),
                    snapshot.getCurrency(), snapshot.getReason()));
        } catch (RuntimeException ex) {
            // After a timeout the provider may still have sent the money: only a check can tell.
            log.error("Outcome of refund {} is unknown and must be checked with the provider", refundId, ex);
            tx.executeWithoutResult(status -> publishReconciliation(payment, "REFUND_OUTCOME_UNKNOWN"));
            throw ex;
        }

        tx.executeWithoutResult(status -> {
            Refund refund = getRefund(refundId);
            if (outcome.completed()) {
                refund.complete(outcome.providerRefundId(), Instant.now(clock));
                refunds.save(refund);
                publishRefund("refund.completed.v1", refund);
            } else {
                refund.fail(Instant.now(clock));
                refunds.save(refund);
                publishRefund("refund.failed.v1", refund);
            }
        });
        return getRefund(refundId);
    }

    @Transactional
    public int expireDuePayments() {
        Instant now = Instant.now(clock);
        List<Payment> due = payments.findByStatusAndExpiresAtBeforeOrderByExpiresAtAsc(
                PaymentStatus.PENDING, now, Limit.of(EXPIRY_BATCH));
        for (Payment payment : due) {
            payment.markExpired(now);
            payments.save(payment);
            publishPayment("payment.expired.v1", payment);
        }
        return due.size();
    }

    private Payment require(UUID paymentId) {
        return payments.findById(paymentId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment", paymentId));
    }

    private void requireOwner(Payment payment, UUID customerId) {
        if (!payment.isOwnedBy(customerId)) {
            throw new ResourceNotFoundException("Payment", payment.getId());
        }
    }

    private boolean amountMatches(Payment payment, PaymentGateway.VerifiedWebhookEvent event) {
        return event.amount() != null
                && payment.getAmount() == event.amount()
                && payment.getCurrency().equalsIgnoreCase(event.currency());
    }

    private void publishPayment(String eventType, Payment payment) {
        outbox.publish(AGGREGATE_TYPE, payment.getId().toString(),
                EventEnvelope.of(eventType, 1, payment.getId().toString(), get(CorrelationIdFilter.MDC_KEY),
                        Map.of(
                                "paymentId", payment.getId().toString(),
                                "bookingId", payment.getBookingId().toString(),
                                "customerId", payment.getCustomerId().toString(),
                                "amount", payment.getAmount(),
                                "currency", payment.getCurrency(),
                                "status", payment.getStatus().name()
                        )));
    }

    private void publishRefund(String eventType, Refund refund) {
        Payment payment = require(refund.getPaymentId());
        outbox.publish(REFUND_AGGREGATE_TYPE, refund.getId().toString(),
                EventEnvelope.of(eventType, 1, refund.getId().toString(), get(CorrelationIdFilter.MDC_KEY),
                        Map.of(
                                "refundId", refund.getId().toString(),
                                "paymentId", refund.getPaymentId().toString(),
                                "customerId", payment.getCustomerId().toString(),
                                "amount", refund.getAmount(),
                                "currency", refund.getCurrency(),
                                "status", refund.getStatus().name()
                        )));
    }

    private void publishReconciliation(Payment payment, String reason) {
        outbox.publish(AGGREGATE_TYPE, payment.getId().toString(),
                EventEnvelope.of("payment.reconciliation.required.v1", 1, payment.getId().toString(),
                        get(CorrelationIdFilter.MDC_KEY),
                        Map.of(
                                "paymentId", payment.getId().toString(),
                                "bookingId", payment.getBookingId().toString(),
                                "reason", reason
                        )));
    }

    private static String truncate(String value) {
        return value == null ? null : value.substring(0, Math.min(value.length(), 500));
    }

    private static String truncatePayload(String value) {
        return value == null ? "" : value.substring(0, Math.min(value.length(), 64_000));
    }

    public record WebhookResult(Outcome outcome, UUID paymentId) {
        public enum Outcome {
            PROCESSED,
            DUPLICATE,
            UNMATCHED,
            REJECTED,
            CONFLICT
        }
    }
}
