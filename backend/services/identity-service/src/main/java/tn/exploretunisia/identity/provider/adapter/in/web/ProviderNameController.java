package tn.exploretunisia.identity.provider.adapter.in.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tn.exploretunisia.commons.web.PageResponse;
import tn.exploretunisia.identity.provider.application.ProviderNames;
import tn.exploretunisia.identity.provider.domain.ProviderProfile;

import java.time.Instant;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin")
@Tag(name = "Provider review")
public class ProviderNameController {

    public record NameProposalResponse(UUID providerId, String name, String proposedName, Instant proposedAt) {

        static NameProposalResponse of(ProviderProfile provider) {
            return new NameProposalResponse(provider.getId(), provider.getBusinessName(), provider.getProposedName(),
                    provider.getNameProposedAt());
        }
    }

    /** @param name as it was read */
    public record AcceptNameRequest(@NotBlank @Size(max = 255) String name) {
    }

    /** @param reason the provider reads it */
    public record RefuseNameRequest(@NotBlank @Size(max = 255) String name, @NotBlank @Size(max = 2000) String reason) {
    }

    private final ProviderNames names;

    public ProviderNameController(ProviderNames names) {
        this.names = names;
    }

    @GetMapping("/provider-names")
    @Operation(summary = "New business names that wait for a decision, the oldest first")
    public PageResponse<NameProposalResponse> waiting(@RequestParam(defaultValue = "0") @Min(0) @Max(100_000) int page,
                                                      @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        var found = names.waiting(PageRequest.of(page, size));
        return PageResponse.of(found.map(NameProposalResponse::of).getContent(), page, size, found.getTotalElements());
    }

    @PostMapping("/providers/{id}/name/accept")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Show the new name to travelers")
    public void accept(@PathVariable UUID id, @Valid @RequestBody AcceptNameRequest request) {
        names.accept(id, request.name());
    }

    @PostMapping("/providers/{id}/name/refuse")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Keep the old name and tell the provider why")
    public void refuse(@PathVariable UUID id, @Valid @RequestBody RefuseNameRequest request) {
        names.refuse(id, request.name(), request.reason().strip());
    }
}
