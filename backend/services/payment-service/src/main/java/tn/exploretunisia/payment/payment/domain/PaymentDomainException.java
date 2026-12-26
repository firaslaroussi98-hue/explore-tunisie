package tn.exploretunisia.payment.payment.domain;

import tn.exploretunisia.commons.error.DomainException;

public class PaymentDomainException extends DomainException {

    private PaymentDomainException(String code, String message) {
        super(code, message);
    }

    static PaymentDomainException notOpen(Payment.PaymentStatus status) {
        return new PaymentDomainException("PAYMENT_NOT_OPEN", "This booking cannot be paid any more: " + status);
    }

    /** The same person clicked twice, or money may have come already: a second attempt could make them pay twice. */
    public static PaymentDomainException inProgress() {
        return new PaymentDomainException("PAYMENT_IN_PROGRESS", "A payment of this booking is still being checked");
    }

    public static PaymentDomainException tooManyAttempts() {
        return new PaymentDomainException("TOO_MANY_PAYMENT_ATTEMPTS", "This booking was tried too many times");
    }

    static PaymentDomainException attemptIsClear(PaymentAttempt.AttemptStatus status) {
        return new PaymentDomainException("ATTEMPT_ALREADY_CLEAR", "The result of this attempt is known: " + status);
    }

    /** Finance staff also travel. */
    public static PaymentDomainException own() {
        return new PaymentDomainException("OWN_PAYMENT", "Another member of the team must handle this money");
    }

    static PaymentDomainException refund(Refund.RefundStatus from, Refund.RefundStatus to) {
        return new PaymentDomainException("REFUND_STATE_CONFLICT", "Cannot move a refund from " + from + " to " + to);
    }
}
