package tn.exploretunisia.review.review.adapter.in.web.dto;

import jakarta.validation.constraints.NotNull;
import tn.exploretunisia.review.review.domain.ReviewModerationStatus;

public record ModerationDecisionRequest(
        @NotNull(message = "Moderation status is required")
        ReviewModerationStatus status,

        String moderatorNotes
) {
}
