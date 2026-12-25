package tn.exploretunisia.payment.payment.adapter.in.web;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tn.exploretunisia.payment.payment.adapter.in.web.dto.RefundResponse;
import tn.exploretunisia.payment.payment.application.PaymentService;
import tn.exploretunisia.payment.payment.domain.Refund.RefundStatus;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin/refunds")
public class AdminRefundController {

    private final PaymentService payments;
    private final PaymentGatewayResolver gateways;

    public AdminRefundController(PaymentService payments, PaymentGatewayResolver gateways) {
        this.payments = payments;
        this.gateways = gateways;
    }

    @GetMapping
    public List<RefundResponse> list(@RequestParam(defaultValue = "REQUESTED") RefundStatus status) {
        return payments.getRefundsByStatus(status).stream().map(RefundResponse::from).toList();
    }

    @PostMapping("/{refundId}/process")
    public RefundResponse process(@PathVariable UUID refundId) {
        return RefundResponse.from(payments.processRefund(refundId, gateways.require(null)));
    }
}
