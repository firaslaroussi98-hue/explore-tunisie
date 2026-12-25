package tn.exploretunisia.identity.user.adapter.in.web.dto;

import java.time.Instant;
import java.util.UUID;

public record UserProfileResponse(
        UUID id,
        String email,
        String firstName,
        String lastName,
        String language,
        Instant createdAt,
        Instant updatedAt
) {
    public static UserProfileResponse from(tn.exploretunisia.identity.user.domain.UserProfile profile) {
        return new UserProfileResponse(
                profile.getId(),
                profile.getEmail(),
                profile.getFirstName(),
                profile.getLastName(),
                profile.getLanguage(),
                profile.getCreatedAt(),
                profile.getUpdatedAt()
        );
    }
}