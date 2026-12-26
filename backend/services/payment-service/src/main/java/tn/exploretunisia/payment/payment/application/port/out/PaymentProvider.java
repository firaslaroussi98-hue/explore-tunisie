package tn.exploretunisia.payment.payment.application.port.out;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/**
 * A payment company. Every call leaves our system, so none is made inside a transaction. A call that throws has an
 * unknown outcome: the company may have done what we asked. Only {@link RefusedException} is a clear no.
 */
public interface PaymentProvider {

    String name();

    Checkout start(NewCheckout checkout);

    /** Checks the signature on the bytes as they came. A message is only a reason to ask {@link #status}. */
    Message readMessage(byte[] body, Map<String, String> headers);

    Status status(String reference);

    /** Whether {@link #refund} may be called with less than was paid. If not, finance returns the part by hand. */
    boolean refundsInPart();

    /** Gives back what was paid with this reference, or a part of it when {@link #refundsInPart()}. */
    String refund(String reference, UUID refundId, long amount, String currency);

    /** @param attemptId the company keeps it and repeats it in its messages and answers */
    record NewCheckout(UUID attemptId, long amount, String currency, String returnUrl, Instant expiresAt) {
    }

    record Checkout(String reference, String url) {
    }

    record Message(String eventId, String type, String reference, UUID attemptId) {
    }

    enum State {PENDING, SUCCEEDED, FAILED, EXPIRED}

    /** @param currency empty when the company does not say it */
    record Status(State state, UUID attemptId, long amount, String currency) {
    }

    /** The company answered no: nothing happened there. */
    class RefusedException extends RuntimeException {
        public RefusedException(String message) {
            super(message);
        }
    }

    class ForgedMessageException extends RuntimeException {
        public ForgedMessageException(String message) {
            super(message);
        }
    }

    /** No company is set up, or it does not answer. */
    class UnavailableException extends RuntimeException {
        public UnavailableException(String message) {
            super(message);
        }
    }
}
