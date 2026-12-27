package tn.exploretunisia.review.review.adapter.in.web.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import tn.exploretunisia.review.review.domain.ReviewModerationStatus;

/** @param moderatorNotes for the staff only */
public record ModerationDecisionRequest(
        @NotNull(message = "Moderation status is required")
        ReviewModerationStatus status,

        @Size(max = 500, message = "Notes must not exceed 500 characters")
        String moderatorNotes
) {
}
