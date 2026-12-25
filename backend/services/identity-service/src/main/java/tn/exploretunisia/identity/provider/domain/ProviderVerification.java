package tn.exploretunisia.identity.provider.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "provider_verification")
public class ProviderVerification {

    public enum VerificationStatus {
        PENDING, VERIFIED, REJECTED;

        public boolean canTransitionTo(VerificationStatus target) {
            return switch (this) {
                case PENDING -> target == VERIFIED || target == REJECTED;
                case VERIFIED, REJECTED -> false; // terminal states
            };
        }
    }

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "provider_profile_id", nullable = false, updatable = false)
    private UUID providerProfileId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    private VerificationStatus status;

    @Column(name = "document_object_key", nullable = false)
    private String documentObjectKey;

    @Column(name = "document_mime_type", nullable = false, length = 100)
    private String documentMimeType;

    @Column(name = "document_size_bytes", nullable = false)
    private long documentSizeBytes;

    @Column(name = "submitted_at", nullable = false, updatable = false)
    private Instant submittedAt;

    @Column(name = "reviewed_at")
    private Instant reviewedAt;

    @Column(name = "reviewer_comment", columnDefinition = "text")
    private String reviewerComment;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    protected ProviderVerification() {
        // for JPA
    }

    public static ProviderVerification create(UUID providerProfileId, String documentObjectKey,
                                             String mimeType, long sizeBytes, Instant now) {
        Objects.requireNonNull(providerProfileId, "providerProfileId");
        Objects.requireNonNull(documentObjectKey, "documentObjectKey");

        ProviderVerification verification = new ProviderVerification();
        verification.id = UUID.randomUUID();
        verification.providerProfileId = providerProfileId;
        verification.status = VerificationStatus.PENDING;
        verification.documentObjectKey = documentObjectKey;
        verification.documentMimeType = mimeType;
        verification.documentSizeBytes = sizeBytes;
        verification.submittedAt = now;
        verification.createdAt = now;
        return verification;
    }

    public void approve(String reviewerComment, Instant now) {
        if (!status.canTransitionTo(VerificationStatus.VERIFIED)) {
            throw new ProviderDomainException("VERIFICATION_ALREADY_DECIDED",
                    "Cannot approve verification in status " + status);
        }
        this.status = VerificationStatus.VERIFIED;
        this.reviewerComment = reviewerComment;
        this.reviewedAt = now;
    }

    public void reject(String reviewerComment, Instant now) {
        if (!status.canTransitionTo(VerificationStatus.REJECTED)) {
            throw new ProviderDomainException("VERIFICATION_ALREADY_DECIDED",
                    "Cannot reject verification in status " + status);
        }
        this.status = VerificationStatus.REJECTED;
        this.reviewerComment = reviewerComment;
        this.reviewedAt = now;
    }

    public boolean isVerified() {
        return VerificationStatus.VERIFIED.equals(status);
    }

    public UUID getId() {
        return id;
    }

    public UUID getProviderProfileId() {
        return providerProfileId;
    }

    public VerificationStatus getStatus() {
        return status;
    }

    public String getDocumentObjectKey() {
        return documentObjectKey;
    }

    public String getDocumentMimeType() {
        return documentMimeType;
    }

    public long getDocumentSizeBytes() {
        return documentSizeBytes;
    }

    public Instant getSubmittedAt() {
        return submittedAt;
    }

    public Instant getReviewedAt() {
        return reviewedAt;
    }

    public String getReviewerComment() {
        return reviewerComment;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}