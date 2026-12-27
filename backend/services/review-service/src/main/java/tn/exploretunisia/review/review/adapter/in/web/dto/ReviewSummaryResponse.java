package tn.exploretunisia.review.review.adapter.in.web.dto;

/** @param averageRating with two decimals; 0 without reviews */
public record ReviewSummaryResponse(double averageRating, long totalReviews) {
}
