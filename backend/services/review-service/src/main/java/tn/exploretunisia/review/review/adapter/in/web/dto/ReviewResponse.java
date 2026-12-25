package tn.exploretunisia.review.review.adapter.in.web.dto;

import tn.exploretunisia.review.review.domain.Review;
import tn.exploretunisia.review.review.domain.ReviewModerationStatus;

import java.time.Instant;
import java.util.UUID;

public record ReviewResponse(
        UUID id,
        UUID bookingId,
        UUID activityId,
        UUID userId,
        int rating,
        String comment,
        ReviewModerationStatus moderationStatus,
        String moderationNotes,
        UUID moderatedBy,
        Instant moderatedAt,
        Instant createdAt,
        Instant updatedAt
) {
    public static ReviewResponse from(Review review) {
        return new ReviewResponse(
                review.getId(),
                review.getBookingId(),
                review.getActivityId(),
                review.getUserId(),
                review.getRating(),
                review.getComment(),
                review.getModerationStatus(),
                review.getModerationNotes(),
                review.getModeratedBy(),
                review.getModeratedAt(),
                review.getCreatedAt(),
                review.getUpdatedAt()
        );
    }
}
