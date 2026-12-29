package tn.exploretunisia.payment.payment.application;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import tn.exploretunisia.commons.error.ResourceNotFoundException;
import tn.exploretunisia.payment.earnings.application.EarningsService;
import tn.exploretunisia.payment.earnings.application.PartnerEarningsService;
import tn.exploretunisia.payment.earnings.domain.Sale;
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
    private final EarningsService earnings;
    private final PartnerEarningsService partnerEarnings;
    private final int commissionPercent;
    private final int partnerPercent;
    private final Clock clock;

    PaymentService(PaymentRepository payments, PaymentAttemptRepository attempts, RefundRepository refunds,
                   RefundService refunding, PaymentEvents events, PaymentLock locked, EarningsService earnings, PartnerEarningsService partnerEarnings,
                   @Value("${etx.payment.commission-percent}") int commissionPercent,
                   @Value("${etx.payment.partner-percent}") int partnerPercent, Clock clock) {
        if (commissionPercent < 0 || commissionPercent > 100) {
            throw new IllegalArgumentException("The commission is a percentage, not " + commissionPercent);
        }
        if (partnerPercent < 0 || partnerPercent > commissionPercent) {
            throw new IllegalArgumentException("A hotel is paid out of the commission of " + commissionPercent + ", so it cannot get " + partnerPercent);
        }
        this.payments = payments;
        this.attempts = attempts;
        this.refunds = refunds;
        this.refunding = refunding;
        this.events = events;
        this.locked = locked;
        this.earnings = earnings;
        this.partnerEarnings = partnerEarnings;
        this.commissionPercent = commissionPercent;
        this.partnerPercent = partnerPercent;
        this.clock = clock;
    }

    /** A payment with everything its owner may see, all from the same moment. The newest attempt and refund come first. */
    public record View(Payment payment, List<PaymentAttempt> attempts, List<Refund> refunds) {
    }

    public void bookingCreated(UUID bookingId, UUID customerId, long amount, String currency, Instant holdExpiresAt) {
        if (payments.existsByBookingId(bookingId)) {
            return;
        }
        try {
            payments.save(Payment.forBooking(bookingId, customerId, amount, currency, holdExpiresAt, commissionPercent, partnerPercent,
                    Instant.now(clock)));
        } catch (DataIntegrityViolationException ex) {
            if (!payments.existsByBookingId(bookingId)) {
                throw ex;
            }
            log.debug("Booking {} already has a payment", bookingId);
        }
    }

    /** Before it was paid. Nobody can pay any more. If somebody already did, the booking was not confirmed yet: all of it goes back. */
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

    /** The rules of the booking decided what goes back; booking-service did the sum. The rest is shared. */
    @Transactional
    public void paidBookingCancelled(UUID bookingId, long refund, Sale sale) {
        Payment payment = lockPaid(bookingId);
        if (refund < 0 || refund > payment.getAmount()) {
            throw new IllegalArgumentException("A refund of " + refund + " for booking " + bookingId + " of " + payment.getAmount());
        }
        if (refund > 0) {
            refunding.request(payment, payment.getSucceededAttemptId(), Refund.Reason.BOOKING_CANCELLED, refund);
        }
        earnings.earned(payment, sale, refund);
    }

    /** It took place, or the travelers did not come: the provider earned the price, and the hotel that brought it its share. */
    @Transactional
    public void bookingFinished(UUID bookingId, Sale sale) {
        Payment payment = lockPaid(bookingId);
        earnings.earned(payment, sale, 0);
        partnerEarnings.earned(payment, sale);
    }

    private Payment lockPaid(UUID bookingId) {
        return payments.lockByBooking(bookingId).filter(Payment::isSucceeded)
                .orElseThrow(() -> new IllegalStateException("Booking " + bookingId + " was not paid here"));
    }

    /** The money came, but the places are gone. */
    @Transactional
    public void bookingCannotBeHonoured(UUID bookingId) {
        Payment payment = lockPaid(bookingId);
        refunding.request(payment, payment.getSucceededAttemptId(), Refund.Reason.LATE_PAYMENT);
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public View get(UUID paymentId, UUID customer) {
        return view(payments.findById(paymentId).filter(one -> one.isOwnedBy(customer))
                .orElseThrow(() -> new ResourceNotFoundException("Payment", paymentId)));
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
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
