package tn.exploretunisia.payment.payment.adapter.in.web;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tn.exploretunisia.payment.payment.application.PaymentService;
import tn.exploretunisia.payment.payment.application.port.out.PaymentGateway;

import java.util.Map;

/**
 * Provider callback endpoint. It is unauthenticated at the HTTP layer on purpose: the
 * provider adapter authenticates every payload cryptographically before any state change.
 * A redirect to the frontend is never treated as proof of payment.
 */
@RestController
@RequestMapping("/api/v1/webhooks/payments")
public class PaymentWebhookController {

    private final PaymentService payments;
    private final PaymentGatewayResolver gateways;

    public PaymentWebhookController(PaymentService payments, PaymentGatewayResolver gateways) {
        this.payments = payments;
        this.gateways = gateways;
    }

    @PostMapping("/{provider}")
    public ResponseEntity<PaymentService.WebhookResult> receive(
            @PathVariable String provider,
            @RequestBody String rawBody,
            @RequestHeader Map<String, String> headers) {
        PaymentGateway gateway = gateways.require(provider);
        PaymentService.WebhookResult result = payments.handleWebhook(provider, gateway, rawBody, headers);
        return ResponseEntity.ok(result);
    }
}
