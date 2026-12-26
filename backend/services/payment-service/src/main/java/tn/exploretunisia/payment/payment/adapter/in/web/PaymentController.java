package tn.exploretunisia.payment.payment.adapter.in.web;

import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tn.exploretunisia.commons.security.CurrentPrincipal;
import tn.exploretunisia.payment.payment.adapter.in.web.dto.PaymentResponse;
import tn.exploretunisia.payment.payment.adapter.in.web.dto.StartPaymentRequest;
import tn.exploretunisia.payment.payment.adapter.in.web.dto.StartPaymentResponse;
import tn.exploretunisia.payment.payment.application.AttemptService;
import tn.exploretunisia.payment.payment.application.CheckoutService;
import tn.exploretunisia.payment.payment.application.PaymentService;
import tn.exploretunisia.payment.payment.application.Providers;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/payments")
public class PaymentController {

    private final PaymentService payments;
    private final CheckoutService checkouts;
    private final AttemptService attempts;
    private final Providers providers;
    private final CurrentPrincipal principal;

    public PaymentController(PaymentService payments, CheckoutService checkouts, AttemptService attempts, Providers providers,
                             CurrentPrincipal principal) {
        this.payments = payments;
        this.checkouts = checkouts;
        this.attempts = attempts;
        this.providers = providers;
        this.principal = principal;
    }

    @GetMapping("/by-booking/{bookingId}")
    @Operation(summary = "The payment of my booking. It exists a moment after the booking: until then the answer is 404.")
    public PaymentResponse getByBooking(@PathVariable UUID bookingId) {
        return PaymentResponse.of(payments.getByBooking(bookingId, principal.userId()), providers.available());
    }

    @PostMapping("/{paymentId}/checkout")
    @Operation(summary = "Get the address of the payment company's page. An attempt that is still open is used again.")
    public StartPaymentResponse checkout(@PathVariable UUID paymentId, @Valid @RequestBody StartPaymentRequest request) {
        return new StartPaymentResponse(checkouts.start(paymentId, principal.userId(), request.language()));
    }

    @PostMapping("/{paymentId}/check")
    @Operation(summary = "The traveler came back: ask the payment company how the open attempt stands.")
    public PaymentResponse check(@PathVariable UUID paymentId) {
        attempts.travelerReturned(paymentId, principal.userId());
        return PaymentResponse.of(payments.get(paymentId, principal.userId()), providers.available());
    }
}
