package tn.exploretunisia.identity.provider.adapter.in.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/**
 * Metadata for a document already uploaded through the private MinIO bucket. The service
 * re-validates ownership of the object key; a client cannot submit another provider's key.
 */
public record SubmitVerificationRequest(
        @NotBlank(message = "Document object key is required")
        @Size(max = 500, message = "Document object key must be at most 500 characters")
        String documentObjectKey,

        @NotBlank(message = "Document MIME type is required")
        @Size(max = 100, message = "Document MIME type must be at most 100 characters")
        String documentMimeType,

        @Positive(message = "Document size must be positive")
        long documentSizeBytes
) {
}
