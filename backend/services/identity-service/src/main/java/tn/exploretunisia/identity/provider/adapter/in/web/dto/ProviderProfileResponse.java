package tn.exploretunisia.identity.provider.adapter.in.web.dto;

import tn.exploretunisia.identity.provider.domain.ProviderProfile;

import java.time.Instant;
import java.util.UUID;

public record ProviderProfileResponse(
        UUID id,
        String businessName,
        String contactEmail,
        String phone,
        String address,
        String registrationNumber,
        String description,
        ProviderProfile.Status status,
        Instant createdAt,
        Instant updatedAt
) {
    public static ProviderProfileResponse from(ProviderProfile profile) {
        return new ProviderProfileResponse(profile.getId(), profile.getBusinessName(), profile.getContactEmail(),
                profile.getPhone(), profile.getAddress(), profile.getRegistrationNumber(), profile.getDescription(),
                profile.getStatus(), profile.getCreatedAt(), profile.getUpdatedAt());
    }
}
