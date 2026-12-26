package tn.exploretunisia.catalog.activity.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.UUID;

/**
 * One version of an activity. It is changed until it is sent, frozen while staff read it, and never changed
 * again once approved. Always read and written under the lock of its activity.
 */
@Entity
@Table(name = "activity_revision")
public class ActivityRevision {

    @Id
    private UUID id;

    @Column(name = "activity_id", nullable = false, updatable = false)
    private UUID activityId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private RevisionStatus status;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false)
    private ActivityContent content;

    /** Why staff refused. It stays while the provider corrects, until the next submission. */
    @Column(name = "decision_reason")
    private String decisionReason;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "submitted_at")
    private Instant submittedAt;

    @Column(name = "decided_at")
    private Instant decidedAt;

    protected ActivityRevision() {
        // for JPA
    }

    public static ActivityRevision start(UUID activityId, ActivityContent content, Instant now) {
        content.requireConsistent();
        ActivityRevision revision = new ActivityRevision();
        revision.id = UUID.randomUUID();
        revision.activityId = activityId;
        revision.status = RevisionStatus.DRAFT;
        revision.content = content;
        revision.createdAt = now;
        return revision;
    }

    public void edit(ActivityContent changed) {
        requireEditable();
        changed.requireConsistent();
        content = changed;
        status = RevisionStatus.DRAFT;
    }

    public void submit(Instant now) {
        requireEditable();
        content.requireComplete();
        status = RevisionStatus.PENDING_REVIEW;
        submittedAt = now;
        decisionReason = null;
        decidedAt = null;
    }

    public void withdraw() {
        requirePending();
        status = RevisionStatus.DRAFT;
        submittedAt = null;
    }

    public void approve(Instant now) {
        requirePending();
        content.requireComplete();
        status = RevisionStatus.APPROVED;
        decidedAt = now;
    }

    public void reject(String reason, Instant now) {
        requirePending();
        status = RevisionStatus.REJECTED;
        decisionReason = reason;
        decidedAt = now;
    }

    public boolean isPending() {
        return status == RevisionStatus.PENDING_REVIEW;
    }

    public void requireEditable() {
        if (status != RevisionStatus.DRAFT && status != RevisionStatus.REJECTED) {
            throw new ActivityDomainException("ACTIVITY_UNDER_REVIEW",
                    "Staff are reading this version; withdraw it to change it");
        }
    }

    private void requirePending() {
        if (!isPending()) {
            throw new ActivityDomainException("ACTIVITY_NOT_WAITING", "No version of this activity waits for a decision");
        }
    }

    public UUID getId() {
        return id;
    }

    public UUID getActivityId() {
        return activityId;
    }

    public RevisionStatus getStatus() {
        return status;
    }

    public ActivityContent getContent() {
        return content;
    }

    public String getDecisionReason() {
        return decisionReason;
    }

    public Instant getSubmittedAt() {
        return submittedAt;
    }
}
