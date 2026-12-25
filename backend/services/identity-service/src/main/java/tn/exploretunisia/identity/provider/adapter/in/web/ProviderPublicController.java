package tn.exploretunisia.identity.provider.adapter.in.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tn.exploretunisia.identity.provider.adapter.in.web.dto.ProviderPublicResponse;
import tn.exploretunisia.identity.provider.application.ProviderService;
import tn.exploretunisia.identity.provider.domain.ProviderProfile;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/providers")
@Tag(name = "Public providers", description = "Public provider profile data")
public class ProviderPublicController {

    private final ProviderService providerService;

    public ProviderPublicController(ProviderService providerService) {
        this.providerService = providerService;
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get the public profile of a provider")
    public ResponseEntity<ProviderPublicResponse> getPublicProfile(@PathVariable UUID id) {
        ProviderProfile profile = providerService.getProviderProfile(id);
        return ResponseEntity.ok(ProviderPublicResponse.from(profile, providerService.isVerified(id)));
    }
}
