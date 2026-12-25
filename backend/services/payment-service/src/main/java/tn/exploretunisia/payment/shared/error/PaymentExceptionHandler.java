package tn.exploretunisia.payment.shared.error;

import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import tn.exploretunisia.commons.error.ApiExceptionHandler;
import tn.exploretunisia.commons.error.Problems;
import tn.exploretunisia.payment.payment.adapter.out.gateway.sandbox.WebhookVerificationException;
import tn.exploretunisia.payment.payment.application.port.out.PaymentGatewayUnavailableException;

/** Payment errors that need a status other than the shared defaults. */
@RestControllerAdvice
@Order(ApiExceptionHandler.ORDER - 1)
public class PaymentExceptionHandler {

    @ExceptionHandler(WebhookVerificationException.class)
    ProblemDetail webhookVerification(WebhookVerificationException ex) {
        return Problems.of(HttpStatus.BAD_REQUEST, "WEBHOOK_VERIFICATION_FAILED", ex.getMessage());
    }

    @ExceptionHandler(PaymentGatewayUnavailableException.class)
    ProblemDetail gatewayUnavailable(PaymentGatewayUnavailableException ex) {
        return Problems.of(HttpStatus.SERVICE_UNAVAILABLE, "PAYMENT_PROVIDER_UNAVAILABLE", ex.getMessage());
    }
}
