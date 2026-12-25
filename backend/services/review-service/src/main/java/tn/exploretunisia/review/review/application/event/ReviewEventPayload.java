package tn.exploretunisia.review.review.application.event;

import tn.exploretunisia.review.review.domain.Review;
import tn.exploretunisia.review.review.domain.ReviewModerationStatus;

import java.time.Instant;
import java.util.UUID;

public record ReviewEventPayload(
        UUID reviewId,
        UUID bookingId,
        UUID activityId,
        UUID userId,
        int rating,
        String comment,
        ReviewModerationStatus moderationStatus,
        Instant createdAt
) {
    public static ReviewEventPayload of(Review review) {
        return new ReviewEventPayload(
                review.getId(),
                review.getBookingId(),
                review.getActivityId(),
                review.getUserId(),
                review.getRating(),
                review.getComment(),
                review.getModerationStatus(),
                review.getCreatedAt()
        );
    }
}
