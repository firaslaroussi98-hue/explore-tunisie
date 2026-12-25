package tn.exploretunisia.identity.provider.adapter.in.web.dto;

import jakarta.validation.constraints.Size;

public record VerificationDecisionRequest(
        @Size(max = 2000, message = "Reviewer comment must be at most 2000 characters")
        String reviewerComment
) {
}
