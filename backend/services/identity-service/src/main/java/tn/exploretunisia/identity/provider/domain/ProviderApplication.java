package tn.exploretunisia.identity.provider.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;
import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;

/** DRAFT to SUBMITTED to APPROVED, REJECTED or CHANGES_REQUESTED, which can be submitted again. */
@Entity
@Table(name = "provider_application")
public class ProviderApplication {

    public enum Status { DRAFT, SUBMITTED, CHANGES_REQUESTED, APPROVED, REJECTED }

    @Id
    private UUID id;
    @Column(name = "provider_profile_id", nullable = false, updatable = false)
    private UUID providerId;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Status status;
    @Column(name = "offers_sea_activities", nullable = false)
    private boolean offersSeaActivities;
    @Column(name = "submitted_at")
    private Instant submittedAt;
    @Column(name = "decided_at")
    private Instant decidedAt;
    @Column(name = "decision_reason")
    private String decisionReason;
    @Column(name = "reminded_at")
    private Instant remindedAt;
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
    @Version
    private long version;

    protected ProviderApplication() {
        // for JPA
    }

    public static ProviderApplication draft(UUID providerId, boolean offersSeaActivities, Instant now) {
        ProviderApplication application = new ProviderApplication();
        application.id = UUID.randomUUID();
        application.providerId = providerId;
        application.status = Status.DRAFT;
        application.offersSeaActivities = offersSeaActivities;
        application.createdAt = now;
        application.updatedAt = now;
        return application;
    }

    public void change(boolean offersSeaActivities, Instant now) {
        requireEditable();
        this.offersSeaActivities = offersSeaActivities;
        this.updatedAt = now;
    }

    public void submit(Set<DocumentType> ready, Instant now) {
        requireEditable();
        Set<DocumentType> missing = EnumSet.copyOf(DocumentType.required(offersSeaActivities));
        missing.removeAll(ready);
        if (!missing.isEmpty()) {
            throw new ProviderDomainException("DOCUMENTS_MISSING", "Missing documents: " + missing);
        }
        status = Status.SUBMITTED;
        submittedAt = now;
        updatedAt = now;
    }

    public void approve(Instant now) {
        decide(Status.APPROVED, null, now);
    }

    public void reject(String reason, Instant now) {
        decide(Status.REJECTED, requireReason(reason), now);
    }

    public void requestChanges(String reason, Instant now) {
        decide(Status.CHANGES_REQUESTED, requireReason(reason), now);
    }

    public void requireEditable() {
        if (status != Status.DRAFT && status != Status.CHANGES_REQUESTED) {
            throw new ProviderDomainException("APPLICATION_NOT_EDITABLE",
                    "An application in status " + status + " cannot be changed");
        }
    }

    public void requireWaiting() {
        if (status != Status.SUBMITTED) {
            throw new ProviderDomainException("APPLICATION_NOT_WAITING",
                    "An application in status " + status + " is not waiting for a decision");
        }
    }

    private void decide(Status decision, String reason, Instant now) {
        requireWaiting();
        status = decision;
        decisionReason = reason;
        decidedAt = now;
        updatedAt = now;
    }

    static String requireReason(String reason) {
        if (reason == null || reason.isBlank()) {
            throw new ProviderDomainException("REASON_REQUIRED", "Say why, so the provider knows what to do");
        }
        return reason.strip();
    }

    /** The documents of a draft that nobody touches are deleted, but never without this warning. */
    public void reminded(Instant now) {
        remindedAt = now;
    }

    public boolean isUntouchedSince(Instant moment) {
        return status == Status.DRAFT && updatedAt.isBefore(moment);
    }

    public UUID getId() {
        return id;
    }

    public UUID getProviderId() {
        return providerId;
    }

    public Status getStatus() {
        return status;
    }

    public boolean isOffersSeaActivities() {
        return offersSeaActivities;
    }

    public Instant getSubmittedAt() {
        return submittedAt;
    }

    public Instant getDecidedAt() {
        return decidedAt;
    }

    public String getDecisionReason() {
        return decisionReason;
    }

    public long getVersion() {
        return version;
    }

    public Instant getRemindedAt() {
        return remindedAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
