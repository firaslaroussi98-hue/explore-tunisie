package tn.exploretunisia.identity.provider.adapter.in.web.dto;

import tn.exploretunisia.identity.provider.domain.ProviderProfile;

import java.util.UUID;

/**
 * Public provider information. Contact email and registration numbers are intentionally
 * omitted because they are private business data.
 */
public record ProviderPublicResponse(
        UUID id,
        String businessName,
        String description,
        String address,
        boolean verified
) {
    public static ProviderPublicResponse from(ProviderProfile profile, boolean verified) {
        return new ProviderPublicResponse(
                profile.getId(),
                profile.getBusinessName(),
                profile.getDescription(),
                profile.getAddress(),
                verified
        );
    }
}
