package tn.exploretunisia.review.review.adapter.in.web.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.Instant;
import java.util.UUID;

/**
 * @param open   whether a review can be written now
 * @param until  the last moment for it
 * @param review what was written; empty before, and after it was deleted
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record BookingReviewResponse(UUID activityId, String activityTitle, boolean open, Instant until, MyReviewResponse review) {
}
