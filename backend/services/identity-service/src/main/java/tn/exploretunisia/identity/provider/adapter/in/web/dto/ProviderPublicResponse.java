package tn.exploretunisia.identity.provider.adapter.in.web.dto;

import tn.exploretunisia.identity.provider.domain.ProviderProfile;

import java.time.Instant;
import java.util.UUID;

/** Only approved providers are public. Contact details and address stay private: many work from home. */
public record ProviderPublicResponse(UUID id, String businessName, String description, Instant memberSince) {

    public static ProviderPublicResponse from(ProviderProfile profile) {
        return new ProviderPublicResponse(profile.getId(), profile.getBusinessName(), profile.getDescription(),
                profile.getApprovedAt());
    }
}
