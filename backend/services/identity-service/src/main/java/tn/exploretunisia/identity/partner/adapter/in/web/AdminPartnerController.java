package tn.exploretunisia.identity.partner.adapter.in.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.PageRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tn.exploretunisia.commons.web.PageResponse;
import tn.exploretunisia.identity.partner.adapter.in.web.dto.PartnerResponse;
import tn.exploretunisia.identity.partner.application.PartnerService;
import tn.exploretunisia.identity.partner.domain.PartnerProfile;
import tn.exploretunisia.identity.provider.adapter.in.web.dto.ApprovalRequest;
import tn.exploretunisia.identity.provider.adapter.in.web.dto.DecisionRequest;
import tn.exploretunisia.identity.provider.adapter.in.web.dto.ReasonRequest;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin/partners")
@Tag(name = "Partner review", description = "Staff decisions about partners (MODERATOR or ADMIN)")
public class AdminPartnerController {

    private static final int MAX_PAGE_SIZE = 50;

    private final PartnerService partners;

    AdminPartnerController(PartnerService partners) {
        this.partners = partners;
    }

    @GetMapping
    @Operation(summary = "List partners in one status, the oldest request first")
    public PageResponse<PartnerResponse> list(@RequestParam(defaultValue = "SUBMITTED") PartnerProfile.Status status,
                                              @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        var found = partners.list(status, PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE)));
        return PageResponse.of(found.map(PartnerResponse::from).getContent(), found.getNumber(), found.getSize(), found.getTotalElements());
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get one partner")
    public PartnerResponse get(@PathVariable UUID id) {
        return PartnerResponse.from(partners.get(id));
    }

    @PostMapping("/{id}/accept")
    @Operation(summary = "Accept a hotel; it gets its link")
    public PartnerResponse accept(@PathVariable UUID id, @Valid @RequestBody ApprovalRequest request) {
        return PartnerResponse.from(partners.accept(id, request.version()));
    }

    @PostMapping("/{id}/refuse")
    @Operation(summary = "Refuse a hotel, with a reason it reads")
    public PartnerResponse refuse(@PathVariable UUID id, @Valid @RequestBody DecisionRequest request) {
        return PartnerResponse.from(partners.refuse(id, request.version(), request.reason()));
    }

    @PostMapping("/{id}/suspend")
    @Operation(summary = "Suspend a partner: new bookings earn nothing, earlier shares are still paid")
    public PartnerResponse suspend(@PathVariable UUID id, @Valid @RequestBody ReasonRequest request) {
        return PartnerResponse.from(partners.suspend(id, request.reason()));
    }

    @PostMapping("/{id}/reactivate")
    @Operation(summary = "End a suspension; the same link works again")
    public PartnerResponse reactivate(@PathVariable UUID id) {
        return PartnerResponse.from(partners.reactivate(id));
    }
}
