package tn.exploretunisia.booking.partner.adapter.in.web;

import io.swagger.v3.oas.annotations.Hidden;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tn.exploretunisia.booking.partner.application.Referrals;

import java.util.UUID;

/** Only for identity-service, whose account has the role ACCOUNT_CHECKER. The gateway never routes /internal. */
@Hidden
@RestController
@RequestMapping("/internal/partners/{id}")
class InternalPartnerController {

    record BroughtResponse(int openBookings, int earnedBookings) {

        static BroughtResponse of(Referrals.Brought brought) {
            return new BroughtResponse(brought.open(), brought.earned());
        }
    }

    private final Referrals referrals;

    InternalPartnerController(Referrals referrals) {
        this.referrals = referrals;
    }

    @GetMapping("/obligations")
    BroughtResponse look(@PathVariable UUID id) {
        return BroughtResponse.of(referrals.look(id));
    }

    /** The same answer. When nothing is open, new bookings count for nobody for the next minutes. */
    @PostMapping("/closing")
    BroughtResponse stop(@PathVariable UUID id) {
        return BroughtResponse.of(referrals.stop(id));
    }
}
