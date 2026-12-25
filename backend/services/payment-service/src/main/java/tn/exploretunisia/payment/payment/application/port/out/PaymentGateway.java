package tn.exploretunisia.payment.payment.application.port.out;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/**
 * Port for an external payment provider. Implementations are responsible for authenticating
 * webhooks and for translating provider-specific payloads into this service's vocabulary.
 *
 * <p>No adapter may report a successful payment without cryptographic verification of the
 * provider's notification.</p>
 */
public interface PaymentGateway {

    String providerName();

    CheckoutSession createCheckout(CheckoutRequest request);

    VerifiedWebhookEvent verifyWebhook(String rawBody, Map<String, String> headers);

    RefundOutcome refund(RefundInstruction instruction);

    record CheckoutRequest(
            UUID paymentId,
            UUID bookingId,
            BigDecimal amount,
            String currency,
            String returnUrl,
            String idempotencyKey
    ) {
    }

    record CheckoutSession(String providerReference, String checkoutUrl, Instant expiresAt) {
    }

    enum WebhookEventType {
        PAYMENT_SUCCEEDED,
        PAYMENT_FAILED,
        REFUND_COMPLETED,
        REFUND_FAILED,
        UNKNOWN
    }

    record VerifiedWebhookEvent(
            String eventId,
            WebhookEventType type,
            String providerReference,
            BigDecimal amount,
            String currency,
            String providerRefundId,
            Instant occurredAt
    ) {
    }

    record RefundInstruction(
            UUID refundId,
            String paymentProviderReference,
            BigDecimal amount,
            String currency,
            String reason
    ) {
    }

    record RefundOutcome(String providerRefundId, boolean completed, String failureReason) {
    }
}
