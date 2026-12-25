package tn.exploretunisia.identity.provider.adapter.in.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tn.exploretunisia.identity.provider.adapter.in.web.dto.VerificationDecisionRequest;
import tn.exploretunisia.identity.provider.adapter.in.web.dto.VerificationResponse;
import tn.exploretunisia.identity.provider.application.ProviderService;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin/provider-verifications")
@Tag(name = "Admin provider verification", description = "Provider verification queue (ADMIN role)")
public class AdminProviderVerificationController {

    private final ProviderService providerService;

    public AdminProviderVerificationController(ProviderService providerService) {
        this.providerService = providerService;
    }

    @GetMapping
    @Operation(summary = "List pending provider verification submissions")
    public ResponseEntity<List<VerificationResponse>> listPending() {
        List<VerificationResponse> body = providerService.getPendingVerifications().stream()
                .map(VerificationResponse::from)
                .toList();
        return ResponseEntity.ok(body);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get a provider verification submission")
    public ResponseEntity<VerificationResponse> get(@PathVariable UUID id) {
        return ResponseEntity.ok(VerificationResponse.from(providerService.getVerification(id)));
    }

    @PostMapping("/{id}/approve")
    @Operation(summary = "Approve a provider verification and publish provider.verified.v1")
    public ResponseEntity<VerificationResponse> approve(@PathVariable UUID id,
                                                        @Valid @RequestBody(required = false)
                                                        VerificationDecisionRequest request) {
        String comment = request == null ? null : request.reviewerComment();
        return ResponseEntity.ok(VerificationResponse.from(
                providerService.approveVerification(id, comment)));
    }

    @PostMapping("/{id}/reject")
    @Operation(summary = "Reject a provider verification and publish provider.verification.rejected.v1")
    public ResponseEntity<VerificationResponse> reject(@PathVariable UUID id,
                                                       @Valid @RequestBody(required = false)
                                                       VerificationDecisionRequest request) {
        String comment = request == null ? null : request.reviewerComment();
        return ResponseEntity.ok(VerificationResponse.from(
                providerService.rejectVerification(id, comment)));
    }
}
