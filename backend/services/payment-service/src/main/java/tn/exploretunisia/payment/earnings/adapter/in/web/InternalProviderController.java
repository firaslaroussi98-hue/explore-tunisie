package tn.exploretunisia.payment.earnings.adapter.in.web;

import io.swagger.v3.oas.annotations.Hidden;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import tn.exploretunisia.payment.earnings.application.EarningsService;
import tn.exploretunisia.payment.earnings.application.PartnerEarningsService;

import java.util.UUID;

/** Only for identity-service, whose account has the role ACCOUNT_CHECKER. The gateway never routes /internal. */
@Hidden
@RestController
class InternalProviderController {

    private final EarningsService earnings;
    private final PartnerEarningsService partners;

    InternalProviderController(EarningsService earnings, PartnerEarningsService partners) {
        this.earnings = earnings;
        this.partners = partners;
    }

    @GetMapping("/internal/providers/{id}/obligations")
    EarningsService.Obligations obligations(@PathVariable UUID id) {
        return earnings.obligations(id);
    }

    @GetMapping("/internal/partners/{id}/obligations")
    EarningsService.Obligations partnerObligations(@PathVariable UUID id) {
        return partners.obligations(id);
    }
}
