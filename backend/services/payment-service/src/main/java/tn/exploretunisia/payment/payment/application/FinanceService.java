package tn.exploretunisia.payment.payment.application;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.exploretunisia.payment.payment.application.port.out.PaymentAttemptRepository;
import tn.exploretunisia.payment.payment.application.port.out.PaymentRepository;
import tn.exploretunisia.payment.payment.application.port.out.RefundRepository;
import tn.exploretunisia.payment.payment.domain.Payment;
import tn.exploretunisia.payment.payment.domain.PaymentAttempt;
import tn.exploretunisia.payment.payment.domain.Refund;
import tn.exploretunisia.payment.payment.domain.Refund.RefundStatus;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** The lists of the finance staff. */
@Service
@Transactional(readOnly = true)
public class FinanceService {

    public enum Refunds {
        /** Refused, or with an unknown outcome: a person must decide. */
        TO_HANDLE(RefundStatus.FAILED, RefundStatus.MANUAL_REQUIRED),
        ON_THE_WAY(RefundStatus.REQUESTED, RefundStatus.PROCESSING),
        COMPLETED(RefundStatus.COMPLETED);

        private final List<RefundStatus> statuses;

        Refunds(RefundStatus... statuses) {
            this.statuses = List.of(statuses);
        }
    }

    public record ToCheck(PaymentAttempt attempt, Payment payment) {
    }

    public record ToReturn(Refund refund, Payment payment, PaymentAttempt attempt) {
    }

    private final PaymentRepository payments;
    private final PaymentAttemptRepository attempts;
    private final RefundRepository refunds;

    FinanceService(PaymentRepository payments, PaymentAttemptRepository attempts, RefundRepository refunds) {
        this.payments = payments;
        this.attempts = attempts;
        this.refunds = refunds;
    }

    public Page<ToCheck> toCheck(Pageable page) {
        Page<PaymentAttempt> found = attempts.findByAttentionSinceIsNotNullOrderByAttentionSince(page);
        Map<UUID, Payment> of = payments(found.map(PaymentAttempt::getPaymentId).getContent());
        return found.map(one -> new ToCheck(one, of.get(one.getPaymentId())));
    }

    public Page<ToReturn> refunds(Refunds which, Pageable page) {
        Page<Refund> found = refunds.findByStatusInOrderByRequestedAt(which.statuses, page);
        Map<UUID, Payment> of = payments(found.map(Refund::getPaymentId).getContent());
        Map<UUID, PaymentAttempt> by = attempts.findAllById(found.map(Refund::getAttemptId).getContent()).stream()
                .collect(Collectors.toMap(PaymentAttempt::getId, Function.identity()));
        return found.map(one -> new ToReturn(one, of.get(one.getPaymentId()), by.get(one.getAttemptId())));
    }

    private Map<UUID, Payment> payments(List<UUID> ids) {
        return payments.findAllById(ids).stream().collect(Collectors.toMap(Payment::getId, Function.identity()));
    }
}
