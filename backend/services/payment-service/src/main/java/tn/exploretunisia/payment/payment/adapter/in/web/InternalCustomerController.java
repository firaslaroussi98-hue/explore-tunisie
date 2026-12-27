package tn.exploretunisia.payment.payment.adapter.in.web;

import io.swagger.v3.oas.annotations.Hidden;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import tn.exploretunisia.payment.payment.application.port.out.PaymentAttemptRepository;
import tn.exploretunisia.payment.payment.application.port.out.RefundRepository;

import java.util.UUID;

/** Only for identity-service, whose account has the role ACCOUNT_CHECKER. The gateway never routes /internal. */
@Hidden
@RestController
class InternalCustomerController {

    /**
     * @param openPayments started, and nobody knows yet for certain how they ended
     * @param openRefunds  money that has not gone back yet
     */
    record ObligationsResponse(int openPayments, int openRefunds) {
    }

    private final PaymentAttemptRepository attempts;
    private final RefundRepository refunds;

    InternalCustomerController(PaymentAttemptRepository attempts, RefundRepository refunds) {
        this.attempts = attempts;
        this.refunds = refunds;
    }

    @GetMapping("/internal/customers/{id}/obligations")
    ObligationsResponse obligations(@PathVariable UUID id) {
        return new ObligationsResponse(attempts.countOpenOf(id), refunds.countOpenOf(id));
    }
}
