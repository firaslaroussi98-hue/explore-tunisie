package tn.exploretunisia.identity.provider.adapter.in.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tn.exploretunisia.identity.provider.adapter.in.web.dto.ProviderPublicResponse;
import tn.exploretunisia.identity.provider.application.ProviderService;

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
    @Operation(summary = "Get the public profile of an approved provider")
    public ProviderPublicResponse getPublicProfile(@PathVariable UUID id) {
        return ProviderPublicResponse.from(providerService.getPublic(id));
    }
}
