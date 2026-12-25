package tn.exploretunisia.identity.provider.adapter.in.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tn.exploretunisia.identity.provider.adapter.in.web.dto.CreateProviderRequest;
import tn.exploretunisia.identity.provider.adapter.in.web.dto.ProviderProfileResponse;
import tn.exploretunisia.identity.provider.adapter.in.web.dto.SubmitVerificationRequest;
import tn.exploretunisia.identity.provider.adapter.in.web.dto.UpdateProviderRequest;
import tn.exploretunisia.identity.provider.adapter.in.web.dto.VerificationResponse;
import tn.exploretunisia.identity.provider.application.ProviderService;
import tn.exploretunisia.identity.provider.domain.ProviderProfile;
import tn.exploretunisia.identity.provider.domain.ProviderVerification;

import java.util.List;

@RestController
@RequestMapping("/api/v1/provider")
@Tag(name = "Provider", description = "Provider business profile and verification (PROVIDER role)")
public class ProviderController {

    private final ProviderService providerService;

    public ProviderController(ProviderService providerService) {
        this.providerService = providerService;
    }

    @GetMapping("/profile")
    @Operation(summary = "Get the current provider profile")
    public ResponseEntity<ProviderProfileResponse> getProfile() {
        ProviderProfile profile = providerService.getCurrentProvider();
        return ResponseEntity.ok(ProviderProfileResponse.from(profile, providerService.isVerified(profile.getId())));
    }

    @PostMapping("/profile")
    @Operation(summary = "Create the provider profile for the authenticated user")
    public ResponseEntity<ProviderProfileResponse> createProfile(@Valid @RequestBody CreateProviderRequest request) {
        ProviderProfile profile = providerService.createProviderProfile(
                request.businessName(),
                request.contactEmail(),
                request.phone(),
                request.address(),
                request.sirenNumber()
        );
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ProviderProfileResponse.from(profile, false));
    }

    @PatchMapping("/profile")
    @Operation(summary = "Update the current provider profile")
    public ResponseEntity<ProviderProfileResponse> updateProfile(@Valid @RequestBody UpdateProviderRequest request) {
        ProviderProfile profile = providerService.updateCurrentProvider(
                request.businessName(),
                request.contactEmail(),
                request.phone(),
                request.address(),
                request.description()
        );
        return ResponseEntity.ok(ProviderProfileResponse.from(profile, providerService.isVerified(profile.getId())));
    }

    @PostMapping("/verifications")
    @Operation(summary = "Submit verification document metadata",
            description = "The document must already be uploaded to the provider's private MinIO prefix.")
    public ResponseEntity<VerificationResponse> submitVerification(
            @Valid @RequestBody SubmitVerificationRequest request) {
        ProviderVerification verification = providerService.submitVerification(
                request.documentObjectKey(),
                request.documentMimeType(),
                request.documentSizeBytes()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(VerificationResponse.from(verification));
    }

    @GetMapping("/verifications")
    @Operation(summary = "List the current provider's verification submissions")
    public ResponseEntity<List<VerificationResponse>> listVerifications() {
        List<VerificationResponse> body = providerService.getCurrentVerifications().stream()
                .map(VerificationResponse::from)
                .toList();
        return ResponseEntity.ok(body);
    }
}
