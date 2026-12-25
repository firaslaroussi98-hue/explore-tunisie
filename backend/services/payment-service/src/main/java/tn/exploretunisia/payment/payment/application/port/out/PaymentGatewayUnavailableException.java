package tn.exploretunisia.payment.payment.application.port.out;

/**
 * Raised when no production payment provider is configured. Returning an explicit 503 is
 * safer than pretending a checkout was created.
 */
public class PaymentGatewayUnavailableException extends RuntimeException {

    public PaymentGatewayUnavailableException(String message) {
        super(message);
    }
}
