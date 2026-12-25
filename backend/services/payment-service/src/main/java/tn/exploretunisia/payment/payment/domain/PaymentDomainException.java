package tn.exploretunisia.payment.payment.domain;

import tn.exploretunisia.commons.error.DomainException;

public class PaymentDomainException extends DomainException {

    public PaymentDomainException(String message) {
        super("PAYMENT_STATE_CONFLICT", message);
    }

    public PaymentDomainException(String errorCode, String message) {
        super(errorCode, message);
    }
}
