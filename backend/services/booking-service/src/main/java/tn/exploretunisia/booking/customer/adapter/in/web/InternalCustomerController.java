package tn.exploretunisia.booking.customer.adapter.in.web;

import io.swagger.v3.oas.annotations.Hidden;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tn.exploretunisia.booking.customer.adapter.out.persistence.CustomerClosures;
import tn.exploretunisia.booking.customer.application.CustomerClosing;

import java.util.UUID;

/** Only for identity-service, whose account has the role ACCOUNT_CHECKER. The gateway never routes /internal. */
@Hidden
@RestController
@RequestMapping("/internal/customers/{id}")
class InternalCustomerController {

    private final CustomerClosing customers;

    InternalCustomerController(CustomerClosing customers) {
        this.customers = customers;
    }

    @GetMapping("/obligations")
    CustomerClosures.Obligations look(@PathVariable UUID id) {
        return customers.look(id);
    }

    /** The same answer. When nothing is open, this customer cannot book for the next minutes. */
    @PostMapping("/closing")
    CustomerClosures.Obligations stopBooking(@PathVariable UUID id) {
        return customers.stopBooking(id);
    }
}
