package tn.exploretunisia.review.review.adapter.in.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import tn.exploretunisia.review.review.domain.ReportTarget;

/**
 * @param target the review, or only its answer
 * @param reason why a colleague's decision is changed; for the staff only
 */
public record LaterPublicationRequest(@NotNull ReportTarget target, @NotBlank @Size(max = 500) String reason) {
}
