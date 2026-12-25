package tn.exploretunisia.review.review.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Content report filed against a review by another user.
 */
@Entity
@Table(name = "review_report")
public class ReviewReport {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "review_id", nullable = false, updatable = false)
    private UUID reviewId;

    @Column(name = "reporter_id", nullable = false, updatable = false)
    private UUID reporterId;

    @Column(name = "reason", nullable = false, length = 1000)
    private String reason;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected ReviewReport() {
        // for JPA
    }

    public static ReviewReport create(UUID reviewId, UUID reporterId, String reason, Instant now) {
        Objects.requireNonNull(reviewId);
        Objects.requireNonNull(reporterId);
        Objects.requireNonNull(reason);

        if (reason.isBlank()) {
            throw new ReviewDomainException("Report reason cannot be blank");
        }

        if (reason.length() > 1000) {
            throw new ReviewDomainException("Report reason exceeds maximum length of 1000 characters");
        }

        ReviewReport report = new ReviewReport();
        report.id = UUID.randomUUID();
        report.reviewId = reviewId;
        report.reporterId = reporterId;
        report.reason = reason;
        report.createdAt = now;
        return report;
    }

    public UUID getId() {
        return id;
    }

    public UUID getReviewId() {
        return reviewId;
    }

    public UUID getReporterId() {
        return reporterId;
    }

    public String getReason() {
        return reason;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
