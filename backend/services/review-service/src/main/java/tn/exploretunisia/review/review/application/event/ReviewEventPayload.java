package tn.exploretunisia.review.review.application.event;

import com.fasterxml.jackson.annotation.JsonInclude;
import tn.exploretunisia.review.review.domain.Review;
import tn.exploretunisia.review.review.domain.ReviewModerationStatus;

import java.util.UUID;

/**
 * The whole state, without the words and without the traveler.
 *
 * @param rating empty while the review is DELETED
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ReviewEventPayload(
        UUID reviewId,
        UUID activityId,
        UUID providerId,
        String activityTitle,
        Integer rating,
        ReviewModerationStatus status
) {
    public static ReviewEventPayload of(Review review) {
        return new ReviewEventPayload(review.getId(), review.getActivityId(), review.getProviderId(),
                review.getActivityTitle(), review.isDeleted() ? null : review.getRating(), review.getModerationStatus());
    }
}
