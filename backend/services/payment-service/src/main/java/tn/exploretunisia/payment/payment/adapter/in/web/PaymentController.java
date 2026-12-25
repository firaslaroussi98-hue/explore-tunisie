package tn.exploretunisia.payment.payment.adapter.in.web;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tn.exploretunisia.payment.payment.adapter.in.web.dto.CheckoutRequest;
import tn.exploretunisia.payment.payment.adapter.in.web.dto.PaymentResponse;
import tn.exploretunisia.payment.payment.adapter.in.web.dto.RefundResponse;
import tn.exploretunisia.payment.payment.application.PaymentService;
import tn.exploretunisia.payment.payment.domain.Refund;
import tn.exploretunisia.payment.shared.security.CurrentPrincipal;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/payments")
public class PaymentController {

    private final PaymentService payments;
    private final PaymentGatewayResolver gateways;
    private final CurrentPrincipal principal;

    public PaymentController(PaymentService payments, PaymentGatewayResolver gateways,
                             CurrentPrincipal principal) {
        this.payments = payments;
        this.gateways = gateways;
        this.principal = principal;
    }

    @GetMapping("/{paymentId}")
    public PaymentResponse get(@PathVariable UUID paymentId) {
        return PaymentResponse.from(payments.getForCustomer(paymentId, principal.userId()));
    }

    @GetMapping("/by-booking/{bookingId}")
    public PaymentResponse getByBooking(@PathVariable UUID bookingId) {
        return PaymentResponse.from(payments.getByBookingForCustomer(bookingId, principal.userId()));
    }

    @GetMapping("/by-booking/{bookingId}/refunds")
    public List<RefundResponse> refundsByBooking(@PathVariable UUID bookingId) {
        return payments.getRefundsForCustomer(bookingId, principal.userId()).stream()
                .map(RefundResponse::from)
                .toList();
    }

    @PostMapping("/{paymentId}/checkout")
    public PaymentResponse checkout(@PathVariable UUID paymentId,
                                    @Valid @RequestBody(required = false) CheckoutRequest request) {
        String returnUrl = request == null ? null : request.returnUrl();
        return PaymentResponse.from(payments.startCheckout(
                paymentId, principal.userId(), returnUrl, gateways.require(null)));
    }

    @GetMapping("/refunds/{refundId}")
    public RefundResponse refund(@PathVariable UUID refundId) {
        return RefundResponse.from(payments.getRefundForCustomer(refundId, principal.userId()));
    }
}
