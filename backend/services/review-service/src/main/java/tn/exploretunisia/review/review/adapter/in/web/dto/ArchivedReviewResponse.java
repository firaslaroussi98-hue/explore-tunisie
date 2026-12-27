package tn.exploretunisia.review.review.adapter.in.web.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import tn.exploretunisia.review.review.domain.EndedBy;
import tn.exploretunisia.review.review.domain.Review;
import tn.exploretunisia.review.review.domain.ReviewModerationStatus;

import java.time.Instant;
import java.util.UUID;

/**
 * For the super administrator.
 *
 * @param accountId       the number of who wrote it, as in the archive of accounts
 * @param rating          empty once it is erased, like the words
 * @param status          what it returns to; empty once it is erased
 * @param restorableUntil empty once it is erased
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ArchivedReviewResponse(UUID id, UUID accountId, UUID activityId, String activityTitle, Integer rating, String comment,
                                     String reply, ReviewModerationStatus status, EndedBy endedBy, Instant createdAt,
                                     Instant validTo, Instant restorableUntil, Instant erasedAt) {

    public static ArchivedReviewResponse from(Review review, Instant restorableUntil) {
        return new ArchivedReviewResponse(review.getId(), review.getUserId(), review.getActivityId(), review.getActivityTitle(),
                review.getRating(), review.getComment(), review.getReplyText(), review.getStatusBefore(), review.getEndedBy(),
                review.getCreatedAt(), review.getValidTo(), restorableUntil, review.getErasedAt());
    }
}
