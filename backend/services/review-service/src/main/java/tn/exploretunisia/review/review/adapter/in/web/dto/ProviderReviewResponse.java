package tn.exploretunisia.review.review.adapter.in.web.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import tn.exploretunisia.review.review.domain.Review;

import java.util.UUID;

/** A published review as the provider sees it: no more about the traveler than everybody, and the state of the answer. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ProviderReviewResponse(UUID id, UUID activityId, String activityTitle, int rating, String comment,
                                     String outingMonth, ReplyResponse reply) {

    public static ProviderReviewResponse from(Review review) {
        return new ProviderReviewResponse(review.getId(), review.getActivityId(), review.getActivityTitle(),
                review.getRating(), review.getComment(), Months.of(review.getOutingAt()), ReplyResponse.of(review));
    }
}
