package tn.exploretunisia.identity.provider.adapter.in.web.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import tn.exploretunisia.identity.provider.domain.ProviderProfile;

import java.time.Instant;
import java.util.UUID;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ProviderProfileResponse(
        UUID id,
        String businessName,
        @Schema(description = "A new name that waits for the team. Travelers do not see it yet.") String proposedName,
        @Schema(description = "Why the last new name was refused") String nameRefusalReason,
        String contactEmail,
        String phone,
        String address,
        String registrationNumber,
        String description,
        ProviderProfile.Status status,
        @Schema(description = "May sell trips with nights") boolean staysAllowed,
        Instant createdAt,
        Instant updatedAt
) {
    public static ProviderProfileResponse from(ProviderProfile profile) {
        return new ProviderProfileResponse(profile.getId(), profile.getBusinessName(), profile.getProposedName(),
                profile.getNameRefusalReason(), profile.getContactEmail(),
                profile.getPhone(), profile.getAddress(), profile.getRegistrationNumber(), profile.getDescription(),
                profile.getStatus(), profile.isStaysAllowed(), profile.getCreatedAt(), profile.getUpdatedAt());
    }
}
