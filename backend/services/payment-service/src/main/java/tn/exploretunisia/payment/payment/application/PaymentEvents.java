package tn.exploretunisia.payment.payment.application;

import com.fasterxml.jackson.annotation.JsonInclude;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;
import tn.exploretunisia.commons.event.EventEnvelope;
import tn.exploretunisia.commons.outbox.OutboxRecorder;
import tn.exploretunisia.commons.web.CorrelationIdFilter;
import tn.exploretunisia.payment.payment.application.port.out.PaymentRepository;
import tn.exploretunisia.payment.payment.domain.Payment;
import tn.exploretunisia.payment.payment.domain.Refund;

import java.time.Instant;
import java.util.UUID;

/** All events of a payment and of its refunds, in order, on one topic. */
@Component
class PaymentEvents {

    static final String TOPIC = "payment.payment.v1";
    static final String SUCCEEDED = "payment.succeeded.v1";
    /** One attempt failed. The payment still waits for another one. */
    static final String FAILED = "payment.failed.v1";
    static final String EXPIRED = "payment.expired.v1";
    static final String CANCELLED = "payment.cancelled.v1";
    static final String TO_CHECK = "payment.reconciliation.required.v1";
    static final String REFUND_REQUESTED = "refund.requested.v1";
    static final String REFUND_COMPLETED = "refund.completed.v1";
    static final String REFUND_FAILED = "refund.failed.v1";

    /** @param amount what the event is about: the payment, or the refund */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    record State(UUID paymentId, UUID bookingId, UUID customerId, long amount, String currency, String status,
                 UUID refundId, String refundStatus, String reason) {
    }

    private final OutboxRecorder outbox;
    private final PaymentRepository payments;

    PaymentEvents(OutboxRecorder outbox, PaymentRepository payments) {
        this.outbox = outbox;
        this.payments = payments;
    }

    /** The caller has locked the payment. */
    void publish(String type, Payment payment, String reason, Instant now) {
        publish(type, payment, payment.getAmount(), null, reason, now);
    }

    void publish(String type, Payment payment, Refund refund, Instant now) {
        publish(type, payment, refund.getAmount(), refund, refund.getReason().name(), now);
    }

    private void publish(String type, Payment payment, long amount, Refund refund, String reason, Instant now) {
        payment.touch(now);
        payments.saveAndFlush(payment);
        String id = payment.getId().toString();
        outbox.record(TOPIC, "Payment", id, EventEnvelope.of(type, 1, id, payment.getVersion(),
                MDC.get(CorrelationIdFilter.MDC_KEY),
                new State(payment.getId(), payment.getBookingId(), payment.getCustomerId(), amount,
                        payment.getCurrency(), payment.getStatus().name(), refund == null ? null : refund.getId(),
                        refund == null ? null : refund.getStatus().name(), reason)));
    }
}
