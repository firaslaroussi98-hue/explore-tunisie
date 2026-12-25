package tn.exploretunisia.review.review.domain;

import java.util.Objects;
import java.util.UUID;

/**
 * Value object representing a user's eligibility to review a specific booking.
 */
public record ReviewEligibility(
        UUID bookingId,
        UUID userId,
        UUID activityId,
        boolean isEligible,
        String reason
) {
    public ReviewEligibility {
        Objects.requireNonNull(bookingId);
        Objects.requireNonNull(userId);
    }

    public static ReviewEligibility eligible(UUID bookingId, UUID userId, UUID activityId) {
        return new ReviewEligibility(bookingId, userId, activityId, true, null);
    }

    public static ReviewEligibility ineligible(UUID bookingId, UUID userId, String reason) {
        return new ReviewEligibility(bookingId, userId, null, false, reason);
    }

    public void requireEligible() {
        if (!isEligible) {
            throw new ReviewDomainException("User is not eligible to review this booking: " + reason);
        }
    }
}
