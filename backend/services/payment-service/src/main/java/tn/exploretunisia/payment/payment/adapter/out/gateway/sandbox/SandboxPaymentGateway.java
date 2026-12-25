package tn.exploretunisia.payment.payment.adapter.out.gateway.sandbox;

import tools.jackson.databind.json.JsonMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.stereotype.Component;
import tn.exploretunisia.payment.payment.application.port.out.PaymentGateway;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Map;
import java.util.UUID;

/**
 * DEVELOPMENT/TEST adapter. It is only created when {@code etx.payment.provider=sandbox}.
 *
 * <p>It signs and verifies sandbox webhooks with HMAC-SHA256 and returns deterministic
 * sandbox references; it never contacts a real payment provider and must not be enabled in
 * production. A real provider adapter must be implemented and verified against the provider's
 * documented API and webhook signature scheme before going live.</p>
 */
@Component
@ConditionalOnProperty(name = "etx.payment.provider", havingValue = "sandbox")
public class SandboxPaymentGateway implements PaymentGateway {

    public static final String SIGNATURE_HEADER = "X-Sandbox-Signature";

    private final JsonMapper objectMapper;
    private final String checkoutBaseUrl;
    private final byte[] webhookSecret;

    public SandboxPaymentGateway(JsonMapper objectMapper, Environment environment,
                                 @Value("${etx.payment.sandbox.checkout-base-url:http://localhost:5173/payment/sandbox}")
                                 String checkoutBaseUrl,
                                 @Value("${etx.payment.sandbox.webhook-secret:}") String webhookSecret) {
        if (environment.acceptsProfiles(Profiles.of("prod"))) {
            throw new IllegalStateException("The sandbox payment provider must never run in production");
        }
        if (webhookSecret == null || webhookSecret.length() < 16) {
            throw new IllegalStateException(
                    "Sandbox payment provider requires etx.payment.sandbox.webhook-secret (>= 16 chars)");
        }
        this.objectMapper = objectMapper;
        this.checkoutBaseUrl = checkoutBaseUrl;
        this.webhookSecret = webhookSecret.getBytes(StandardCharsets.UTF_8);
    }

    @Override
    public String providerName() {
        return "sandbox";
    }

    @Override
    public CheckoutSession createCheckout(CheckoutRequest request) {
        String reference = "sbx_" + UUID.randomUUID();
        String checkoutUrl = checkoutBaseUrl
                + "?paymentId=" + request.paymentId()
                + "&reference=" + reference;
        return new CheckoutSession(reference, checkoutUrl, Instant.now().plusSeconds(900));
    }

    @Override
    public VerifiedWebhookEvent verifyWebhook(String rawBody, Map<String, String> headers) {
        String provided = header(headers, SIGNATURE_HEADER);
        if (provided == null || provided.isBlank()) {
            throw new WebhookVerificationException("Missing webhook signature");
        }
        String normalized = provided.startsWith("sha256=") ? provided.substring("sha256=".length()) : provided;
        String expected = hmacHex(rawBody);
        if (!MessageDigest.isEqual(expected.getBytes(StandardCharsets.US_ASCII),
                normalized.toLowerCase().getBytes(StandardCharsets.US_ASCII))) {
            throw new WebhookVerificationException("Invalid webhook signature");
        }

        SandboxWebhook event;
        try {
            event = objectMapper.readValue(rawBody, SandboxWebhook.class);
        } catch (Exception e) {
            throw new WebhookVerificationException("Malformed webhook payload");
        }
        if (event.eventId() == null || event.eventType() == null || event.providerReference() == null) {
            throw new WebhookVerificationException("Webhook is missing required fields");
        }
        return new VerifiedWebhookEvent(
                event.eventId(),
                mapType(event.eventType()),
                event.providerReference(),
                event.amount(),
                event.currency(),
                event.providerRefundId(),
                event.occurredAt() == null ? Instant.now() : event.occurredAt()
        );
    }

    @Override
    public RefundOutcome refund(RefundInstruction instruction) {
        return new RefundOutcome("sbxrf_" + UUID.randomUUID(), true, null);
    }

    private WebhookEventType mapType(String type) {
        return switch (type) {
            case "payment.succeeded" -> WebhookEventType.PAYMENT_SUCCEEDED;
            case "payment.failed" -> WebhookEventType.PAYMENT_FAILED;
            case "refund.completed" -> WebhookEventType.REFUND_COMPLETED;
            case "refund.failed" -> WebhookEventType.REFUND_FAILED;
            default -> WebhookEventType.UNKNOWN;
        };
    }

    private String hmacHex(String body) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(webhookSecret, "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(body.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException("Unable to compute webhook signature", e);
        }
    }

    private static String header(Map<String, String> headers, String name) {
        return headers.entrySet().stream()
                .filter(e -> e.getKey().equalsIgnoreCase(name))
                .map(Map.Entry::getValue)
                .findFirst()
                .orElse(null);
    }

    private record SandboxWebhook(
            String eventId,
            String eventType,
            String providerReference,
            BigDecimal amount,
            String currency,
            String providerRefundId,
            Instant occurredAt
    ) {
    }
}
