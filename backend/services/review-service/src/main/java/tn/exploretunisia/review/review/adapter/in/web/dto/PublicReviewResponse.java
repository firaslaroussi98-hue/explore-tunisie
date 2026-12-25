package tn.exploretunisia.review.review.adapter.in.web.dto;

import tn.exploretunisia.review.review.domain.Review;

import java.time.Instant;
import java.util.UUID;

/** What anyone may see: nothing about the traveler, the booking or the moderator. */
public record PublicReviewResponse(UUID id, UUID activityId, int rating, String comment, Instant createdAt) {

    public static PublicReviewResponse from(Review review) {
        return new PublicReviewResponse(review.getId(), review.getActivityId(), review.getRating(),
                review.getComment(), review.getCreatedAt());
    }
}
