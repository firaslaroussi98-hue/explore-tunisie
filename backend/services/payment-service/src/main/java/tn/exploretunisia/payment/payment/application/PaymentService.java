package tn.exploretunisia.payment.payment.application;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.exploretunisia.commons.error.ResourceNotFoundException;
import tn.exploretunisia.payment.payment.application.port.out.PaymentAttemptRepository;
import tn.exploretunisia.payment.payment.application.port.out.PaymentRepository;
import tn.exploretunisia.payment.payment.application.port.out.RefundRepository;
import tn.exploretunisia.payment.payment.domain.Payment;
import tn.exploretunisia.payment.payment.domain.Payment.PaymentStatus;
import tn.exploretunisia.payment.payment.domain.PaymentAttempt;
import tn.exploretunisia.payment.payment.domain.Refund;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Follows the bookings: each gets a payment, which ends with the time its places are held. */
@Service
public class PaymentService {

    private static final Logger log = LoggerFactory.getLogger(PaymentService.class);
    private static final Limit BATCH = Limit.of(100);

    private final PaymentRepository payments;
    private final PaymentAttemptRepository attempts;
    private final RefundRepository refunds;
    private final RefundService refunding;
    private final PaymentEvents events;
    private final PaymentLock locked;
    private final Clock clock;

    PaymentService(PaymentRepository payments, PaymentAttemptRepository attempts, RefundRepository refunds,
                   RefundService refunding, PaymentEvents events, PaymentLock locked, Clock clock) {
        this.payments = payments;
        this.attempts = attempts;
        this.refunds = refunds;
        this.refunding = refunding;
        this.events = events;
        this.locked = locked;
        this.clock = clock;
    }

    /** A payment with everything its owner may see. The newest attempt and refund come first. */
    public record View(Payment payment, List<PaymentAttempt> attempts, List<Refund> refunds) {
    }

    public void bookingCreated(UUID bookingId, UUID customerId, long amount, String currency, Instant holdExpiresAt) {
        if (payments.existsByBookingId(bookingId)) {
            return;
        }
        try {
            payments.save(Payment.forBooking(bookingId, customerId, amount, currency, holdExpiresAt, Instant.now(clock)));
        } catch (DataIntegrityViolationException ex) {
            if (!payments.existsByBookingId(bookingId)) {
                throw ex;
            }
            log.debug("Booking {} already has a payment", bookingId);
        }
    }

    /** Nobody can pay any more. If somebody already did, the booking was not confirmed yet: all of it goes back. */
    @Transactional
    public void bookingCancelled(UUID bookingId) {
        payments.lockByBooking(bookingId).ifPresent(payment -> {
            Instant now = Instant.now(clock);
            if (payment.isSucceeded()) {
                refunding.request(payment, payment.getSucceededAttemptId(), Refund.Reason.BOOKING_CANCELLED);
            } else if (payment.end(PaymentStatus.CANCELLED, now)) {
                events.publish(PaymentEvents.CANCELLED, payment, (String) null, now);
            }
        });
    }

    /** The money came, but the places are gone. */
    @Transactional
    public void bookingCannotBeHonoured(UUID bookingId) {
        Payment payment = payments.lockByBooking(bookingId)
                .orElseThrow(() -> new IllegalStateException("A refund is needed for unknown booking " + bookingId));
        if (!payment.isSucceeded()) {
            throw new IllegalStateException("A refund is needed for booking " + bookingId + ", which was not paid");
        }
        refunding.request(payment, payment.getSucceededAttemptId(), Refund.Reason.LATE_PAYMENT);
    }

    @Transactional(readOnly = true)
    public View get(UUID paymentId, UUID customer) {
        return view(payments.findById(paymentId).filter(one -> one.isOwnedBy(customer))
                .orElseThrow(() -> new ResourceNotFoundException("Payment", paymentId)));
    }

    @Transactional(readOnly = true)
    public View getByBooking(UUID bookingId, UUID customer) {
        return view(payments.findByBookingId(bookingId).filter(one -> one.isOwnedBy(customer))
                .orElseThrow(() -> new ResourceNotFoundException("Payment", bookingId)));
    }

    private View view(Payment payment) {
        return new View(payment, attempts.findByPaymentIdOrderByCreatedAtDesc(payment.getId()),
                refunds.findByPaymentIdOrderByRequestedAtDesc(payment.getId()));
    }

    /** The places are no longer held. An attempt that is still open stays watched: its money may be on the way. */
    public int expireDue() {
        Instant now = Instant.now(clock);
        int expired = 0;
        for (UUID id : payments.findDue(now, BATCH)) {
            try {
                expired += locked.payment(id, payment -> {
                    if (!payment.end(PaymentStatus.EXPIRED, now)) {
                        return 0;
                    }
                    events.publish(PaymentEvents.EXPIRED, payment, (String) null, now);
                    return 1;
                });
            } catch (RuntimeException ex) {
                log.error("Payment {} could not be ended", id, ex);
            }
        }
        return expired;
    }
}
