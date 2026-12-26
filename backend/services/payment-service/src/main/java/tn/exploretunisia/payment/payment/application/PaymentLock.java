package tn.exploretunisia.payment.payment.application;

import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tn.exploretunisia.commons.error.ResourceNotFoundException;
import tn.exploretunisia.payment.payment.application.port.out.PaymentAttemptRepository;
import tn.exploretunisia.payment.payment.application.port.out.PaymentRepository;
import tn.exploretunisia.payment.payment.application.port.out.RefundRepository;
import tn.exploretunisia.payment.payment.domain.Payment;
import tn.exploretunisia.payment.payment.domain.PaymentAttempt;
import tn.exploretunisia.payment.payment.domain.Refund;

import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;
import java.util.function.Function;

/**
 * Every change of a payment, its attempts and its refunds happens in a transaction that first locks the payment. So
 * two messages, two clicks or two servers never decide at the same moment.
 */
@Component
class PaymentLock {

    private final PaymentRepository payments;
    private final PaymentAttemptRepository attempts;
    private final RefundRepository refunds;
    private final TransactionTemplate transaction;

    PaymentLock(PaymentRepository payments, PaymentAttemptRepository attempts, RefundRepository refunds,
                PlatformTransactionManager transactions) {
        this.payments = payments;
        this.attempts = attempts;
        this.refunds = refunds;
        this.transaction = new TransactionTemplate(transactions);
    }

    <T> T payment(UUID id, Function<Payment, T> action) {
        return transaction.execute(status -> action.apply(lock(id)));
    }

    <T> T attempt(UUID id, BiFunction<Payment, PaymentAttempt, T> action) {
        return transaction.execute(status -> {
            Payment payment = lock(attempts.findPaymentId(id).orElseThrow(() -> new ResourceNotFoundException("Attempt", id)));
            return action.apply(payment, attempts.findById(id).orElseThrow());
        });
    }

    void changeAttempt(UUID id, BiConsumer<Payment, PaymentAttempt> action) {
        attempt(id, (payment, attempt) -> {
            action.accept(payment, attempt);
            return null;
        });
    }

    <T> T refund(UUID id, BiFunction<Payment, Refund, T> action) {
        return transaction.execute(status -> {
            Payment payment = lock(refunds.findPaymentId(id).orElseThrow(() -> new ResourceNotFoundException("Refund", id)));
            return action.apply(payment, refunds.findById(id).orElseThrow());
        });
    }

    private Payment lock(UUID id) {
        return payments.lock(id).orElseThrow(() -> new ResourceNotFoundException("Payment", id));
    }
}
