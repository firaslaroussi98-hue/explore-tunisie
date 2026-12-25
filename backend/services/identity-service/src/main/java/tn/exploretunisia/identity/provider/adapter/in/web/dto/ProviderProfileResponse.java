package tn.exploretunisia.identity.provider.adapter.in.web.dto;

import java.time.Instant;
import java.util.UUID;

public record ProviderProfileResponse(
        UUID id,
        UUID userId,
        String businessName,
        String contactEmail,
        String phone,
        String address,
        String sirenNumber,
        String description,
        boolean verified,
        Instant createdAt,
        Instant updatedAt
) {
    public static ProviderProfileResponse from(tn.exploretunisia.identity.provider.domain.ProviderProfile profile, boolean verified) {
        return new ProviderProfileResponse(
                profile.getId(),
                profile.getUserProfileId(),
                profile.getBusinessName(),
                profile.getContactEmail(),
                profile.getPhone(),
                profile.getAddress(),
                profile.getSirenNumber(),
                profile.getDescription(),
                verified,
                profile.getCreatedAt(),
                profile.getUpdatedAt()
        );
    }
}