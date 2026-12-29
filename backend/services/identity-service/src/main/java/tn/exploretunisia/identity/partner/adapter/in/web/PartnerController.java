package tn.exploretunisia.identity.partner.adapter.in.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tn.exploretunisia.identity.partner.adapter.in.web.dto.PartnerApplicationRequest;
import tn.exploretunisia.identity.partner.adapter.in.web.dto.PartnerContactRequest;
import tn.exploretunisia.identity.partner.adapter.in.web.dto.PartnerPublicResponse;
import tn.exploretunisia.identity.partner.adapter.in.web.dto.PartnerResponse;
import tn.exploretunisia.identity.partner.application.PartnerService;
import tn.exploretunisia.identity.user.application.UserService;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Partner", description = "Hotels that send travelers to the site")
public class PartnerController {

    private final PartnerService partners;
    private final UserService users;

    PartnerController(PartnerService partners, UserService users) {
        this.partners = partners;
        this.users = users;
    }

    @GetMapping("/me/partner-application")
    @Operation(summary = "Get my request, or my partner account once it is accepted")
    public PartnerResponse get() {
        return PartnerResponse.from(partners.getOwn());
    }

    @PutMapping("/me/partner-application")
    @Operation(summary = "Ask to become a partner, correct a request that waits, or ask again after a refusal")
    public PartnerResponse apply(@Valid @RequestBody PartnerApplicationRequest request) {
        // Before the transaction: it may write the profile that the transaction then holds.
        users.registerCurrentUser(null, null, null);
        return PartnerResponse.from(partners.apply(request.toDetails()));
    }

    @PatchMapping("/partner/profile")
    @Operation(summary = "Change how the team reaches me; the name and the number stay as they were checked")
    public PartnerResponse changeContact(@Valid @RequestBody PartnerContactRequest request) {
        return PartnerResponse.from(partners.changeContact(request.contactEmail().strip(), request.phone().strip(), request.address().strip()));
    }

    @GetMapping("/partners/{code}")
    @Operation(summary = "Get the name of the hotel behind a link")
    public PartnerPublicResponse getPublic(@PathVariable String code) {
        return new PartnerPublicResponse(partners.getPublic(code).getName());
    }
}
