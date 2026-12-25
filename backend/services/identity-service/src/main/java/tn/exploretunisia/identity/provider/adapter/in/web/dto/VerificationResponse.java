package tn.exploretunisia.identity.provider.adapter.in.web.dto;

import tn.exploretunisia.identity.provider.domain.ProviderVerification;

import java.time.Instant;
import java.util.UUID;

public record VerificationResponse(
        UUID id,
        UUID providerProfileId,
        String status,
        String documentMimeType,
        long documentSizeBytes,
        Instant submittedAt,
        Instant reviewedAt,
        String reviewerComment
) {
    public static VerificationResponse from(ProviderVerification verification) {
        return new VerificationResponse(
                verification.getId(),
                verification.getProviderProfileId(),
                verification.getStatus().name(),
                verification.getDocumentMimeType(),
                verification.getDocumentSizeBytes(),
                verification.getSubmittedAt(),
                verification.getReviewedAt(),
                verification.getReviewerComment()
        );
    }
}
