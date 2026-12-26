package tn.exploretunisia.catalog.activity.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/**
 * Audit trail for activity lifecycle changes (moderation accountability).
 */
@Entity
@Table(name = "activity_status_history")
public class ActivityStatusHistory {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "activity_id", nullable = false, updatable = false)
    private UUID activityId;

    @Enumerated(EnumType.STRING)
    @Column(name = "action", nullable = false, length = 16)
    private ActivityAction action;

    @Enumerated(EnumType.STRING)
    @Column(name = "from_status", length = 32)
    private ActivityStatus fromStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "to_status", nullable = false, length = 32)
    private ActivityStatus toStatus;

    @Column(name = "changed_by", length = 128)
    private String changedBy;

    @Column(name = "reason")
    private String reason;

    @Column(name = "changed_at", nullable = false, updatable = false)
    private Instant changedAt;

    protected ActivityStatusHistory() {
        // for JPA
    }

    public static ActivityStatusHistory record(UUID activityId, ActivityAction action, ActivityStatus from,
                                               ActivityStatus to, String changedBy, String reason, Instant now) {
        ActivityStatusHistory h = new ActivityStatusHistory();
        h.id = UUID.randomUUID();
        h.activityId = activityId;
        h.action = action;
        h.fromStatus = from;
        h.toStatus = to;
        h.changedBy = changedBy;
        h.reason = reason;
        h.changedAt = now;
        return h;
    }

    public UUID getId() {
        return id;
    }

    public UUID getActivityId() {
        return activityId;
    }

    public ActivityAction getAction() {
        return action;
    }

    public ActivityStatus getFromStatus() {
        return fromStatus;
    }

    public ActivityStatus getToStatus() {
        return toStatus;
    }

    public String getChangedBy() {
        return changedBy;
    }

    public String getReason() {
        return reason;
    }

    public Instant getChangedAt() {
        return changedAt;
    }
}
