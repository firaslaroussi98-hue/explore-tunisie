package tn.exploretunisia.review.review.adapter.in.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import tn.exploretunisia.review.review.domain.ReportTarget;

public record ReportReviewRequest(
        @NotNull(message = "Target is required")
        ReportTarget target,

        @NotBlank(message = "Reason is required")
        @Size(max = 1000, message = "Reason must not exceed 1000 characters")
        String reason
) {
}
