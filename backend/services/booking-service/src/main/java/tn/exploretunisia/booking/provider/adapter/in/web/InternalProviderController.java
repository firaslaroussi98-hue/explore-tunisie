package tn.exploretunisia.booking.provider.adapter.in.web;

import io.swagger.v3.oas.annotations.Hidden;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tn.exploretunisia.booking.provider.application.ProviderClosing;

import java.util.UUID;

/** Only for identity-service, whose account has the role ACCOUNT_CHECKER. The gateway never routes /internal. */
@Hidden
@RestController
@RequestMapping("/internal/providers/{id}")
class InternalProviderController {

    record SalesResponse(int openBookings, int earnedBookings) {

        static SalesResponse of(ProviderClosing.Sales sales) {
            return new SalesResponse(sales.open(), sales.earned());
        }
    }

    private final ProviderClosing providers;

    InternalProviderController(ProviderClosing providers) {
        this.providers = providers;
    }

    @GetMapping("/obligations")
    SalesResponse look(@PathVariable UUID id) {
        return SalesResponse.of(providers.look(id));
    }

    /** The same answer. When it is 0, nobody can book with this provider for the next minutes. */
    @PostMapping("/closing")
    SalesResponse stopSelling(@PathVariable UUID id) {
        return SalesResponse.of(providers.stopSelling(id));
    }
}
