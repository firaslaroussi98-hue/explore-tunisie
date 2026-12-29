package tn.exploretunisia.identity.provider.adapter.in.web;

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
import tn.exploretunisia.identity.provider.adapter.in.web.dto.ApplicationResponse;
import tn.exploretunisia.identity.provider.adapter.in.web.dto.ApprovalRequest;
import tn.exploretunisia.identity.provider.adapter.in.web.dto.DecisionRequest;
import tn.exploretunisia.identity.provider.adapter.in.web.dto.ProviderProfileResponse;
import tn.exploretunisia.identity.provider.adapter.in.web.dto.ReasonRequest;
import tn.exploretunisia.identity.provider.application.ProviderApplicationService;
import tn.exploretunisia.identity.provider.application.ProviderDocumentService;
import tn.exploretunisia.identity.provider.domain.ProviderApplication;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin")
@Tag(name = "Provider review", description = "Staff decisions about providers (MODERATOR or ADMIN)")
public class AdminProviderController {

    private static final int MAX_PAGE_SIZE = 50;

    private final ProviderApplicationService applications;
    private final ProviderDocumentService documents;

    public AdminProviderController(ProviderApplicationService applications, ProviderDocumentService documents) {
        this.applications = applications;
        this.documents = documents;
    }

    @GetMapping("/provider-applications")
    @Operation(summary = "List applications in one status, oldest first")
    public PageResponse<ApplicationResponse> list(
            @RequestParam(defaultValue = "SUBMITTED") ProviderApplication.Status status,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        var found = applications.list(status,
                PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE)));
        return PageResponse.of(found.map(ApplicationResponse::from).getContent(), found.getNumber(), found.getSize(),
                found.getTotalElements());
    }

    @GetMapping("/provider-applications/{id}")
    @Operation(summary = "Get one application")
    public ApplicationResponse get(@PathVariable UUID id) {
        return ApplicationResponse.from(applications.get(id));
    }

    /** POST, because every call is written to the audit log. */
    @PostMapping("/provider-applications/{id}/documents/{documentId}/link")
    @Operation(summary = "Get a download link valid for one minute; the opening is logged")
    public ProviderDocumentService.DocumentLink open(@PathVariable UUID id, @PathVariable UUID documentId) {
        return documents.open(id, documentId);
    }

    @PostMapping("/provider-applications/{id}/approve")
    @Operation(summary = "Approve an application")
    public ApplicationResponse approve(@PathVariable UUID id, @Valid @RequestBody ApprovalRequest request) {
        return ApplicationResponse.from(applications.approve(id, request.version()));
    }

    @PostMapping("/provider-applications/{id}/reject")
    @Operation(summary = "Reject an application")
    public ApplicationResponse reject(@PathVariable UUID id, @Valid @RequestBody DecisionRequest request) {
        return ApplicationResponse.from(applications.reject(id, request.version(), request.reason()));
    }

    @PostMapping("/provider-applications/{id}/request-changes")
    @Operation(summary = "Send an application back to the applicant")
    public ApplicationResponse requestChanges(@PathVariable UUID id, @Valid @RequestBody DecisionRequest request) {
        return ApplicationResponse.from(applications.requestChanges(id, request.version(), request.reason()));
    }

    @PostMapping("/providers/{id}/suspend")
    @Operation(summary = "Suspend an approved provider")
    public ProviderProfileResponse suspend(@PathVariable UUID id, @Valid @RequestBody ReasonRequest request) {
        return ProviderProfileResponse.from(applications.suspend(id, request.reason()));
    }

    @PostMapping("/providers/{id}/stays/withdraw")
    @Operation(summary = "Take back the permission to sell trips with nights")
    public ApplicationResponse withdrawStays(@PathVariable UUID id, @Valid @RequestBody ReasonRequest request) {
        return ApplicationResponse.from(applications.withdrawStays(id, request.reason()));
    }

    @PostMapping("/providers/{id}/reactivate")
    @Operation(summary = "End a suspension")
    public ProviderProfileResponse reactivate(@PathVariable UUID id) {
        return ProviderProfileResponse.from(applications.reactivate(id));
    }
}
