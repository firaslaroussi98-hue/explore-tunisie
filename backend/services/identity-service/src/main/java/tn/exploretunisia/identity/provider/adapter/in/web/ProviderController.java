package tn.exploretunisia.identity.provider.adapter.in.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tn.exploretunisia.identity.provider.adapter.in.web.dto.ProviderProfileResponse;
import tn.exploretunisia.identity.provider.adapter.in.web.dto.UpdateProviderRequest;
import tn.exploretunisia.identity.provider.application.ProviderService;

@RestController
@RequestMapping("/api/v1/provider")
@Tag(name = "Provider", description = "Business profile of an approved provider")
public class ProviderController {

    private final ProviderService providerService;

    public ProviderController(ProviderService providerService) {
        this.providerService = providerService;
    }

    @GetMapping("/profile")
    @Operation(summary = "Get the current provider profile")
    public ProviderProfileResponse getProfile() {
        return ProviderProfileResponse.from(providerService.getCurrentProvider());
    }

    @PatchMapping("/profile")
    @Operation(summary = "Update the current provider profile")
    public ProviderProfileResponse updateProfile(@Valid @RequestBody UpdateProviderRequest request) {
        return ProviderProfileResponse.from(providerService.updateCurrentProvider(request.businessName(),
                request.contactEmail(), request.phone(), request.address(), request.description()));
    }
}
