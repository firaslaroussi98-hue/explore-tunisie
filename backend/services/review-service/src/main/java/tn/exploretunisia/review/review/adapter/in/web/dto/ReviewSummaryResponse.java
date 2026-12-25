package tn.exploretunisia.review.review.adapter.in.web.dto;

import java.util.UUID;

public record ReviewSummaryResponse(
        UUID activityId,
        double averageRating,
        long totalReviews
) {
}
