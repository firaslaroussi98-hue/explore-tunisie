package tn.exploretunisia.review.review.adapter.in.web.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import tn.exploretunisia.review.review.domain.Review;
import tn.exploretunisia.review.review.domain.ReviewModerationStatus;

import java.time.Instant;
import java.util.UUID;

/** A review as its author sees it: its state, but not the notes of the staff. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record MyReviewResponse(UUID id, UUID bookingId, UUID activityId, String activityTitle, int rating, String comment,
                               ReviewModerationStatus status, Instant createdAt, String reply) {

    public static MyReviewResponse from(Review review) {
        return new MyReviewResponse(review.getId(), review.getBookingId(), review.getActivityId(), review.getActivityTitle(),
                review.getRating(), review.getComment(), review.getModerationStatus(), review.getCreatedAt(),
                review.getPublicReply());
    }
}
