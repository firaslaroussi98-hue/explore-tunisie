package tn.exploretunisia.review.review.adapter.in.web.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import tn.exploretunisia.review.review.domain.Review;

import java.util.UUID;

/**
 * What anyone may see: nothing about the traveler, the booking or the moderator.
 *
 * @param outingMonth such as 2027-01; the exact day would say more about who it was
 * @param reply       of the provider, once staff approved it
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record PublicReviewResponse(UUID id, UUID activityId, String activityTitle, int rating, String comment,
                                   String outingMonth, String reply) {

    public static PublicReviewResponse from(Review review) {
        return new PublicReviewResponse(review.getId(), review.getActivityId(), review.getActivityTitle(),
                review.getRating(), review.getComment(), Months.of(review.getOutingAt()), review.getPublicReply());
    }
}
