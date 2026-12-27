package tn.exploretunisia.review.review.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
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

    /** Empty once that account was erased. */
    @Column(name = "reporter_id")
    private UUID reporterId;

    @Enumerated(EnumType.STRING)
    @Column(name = "target", nullable = false, length = 8, updatable = false)
    private ReportTarget target;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 8)
    private ReportStatus status;

    @Column(name = "reason", nullable = false, length = 1000)
    private String reason;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected ReviewReport() {
        // for JPA
    }

    public static ReviewReport create(UUID reviewId, UUID reporterId, ReportTarget target, String reason, Instant now) {
        Objects.requireNonNull(reviewId);
        Objects.requireNonNull(reporterId);
        Objects.requireNonNull(target);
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
        report.target = target;
        report.status = ReportStatus.OPEN;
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

    public ReportTarget getTarget() {
        return target;
    }

    public ReportStatus getStatus() {
        return status;
    }

    public String getReason() {
        return reason;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
