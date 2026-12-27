package tn.exploretunisia.review.review.domain;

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

/**
 * Review aggregate, with the one answer of the provider. Users can review completed bookings once; reviews and
 * answers require moderation before publication. The words never change: they can only be archived, and erased later.
 */
@Entity
@Table(name = "review")
public class Review {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "booking_id", nullable = false, updatable = false, unique = true)
    private UUID bookingId;

    @Column(name = "activity_id", nullable = false, updatable = false)
    private UUID activityId;

    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    /** Empty for reviews from before it was copied. */
    @Column(name = "provider_id", updatable = false)
    private UUID providerId;

    @Column(name = "activity_title", updatable = false)
    private String activityTitle;

    @Column(name = "outing_at", updatable = false)
    private Instant outingAt;

    /** Empty once the review is erased. */
    @Column(name = "rating")
    private Integer rating;

    @Column(name = "comment", length = 2000)
    private String comment;

    @Enumerated(EnumType.STRING)
    @Column(name = "moderation_status", nullable = false, length = 32)
    private ReviewModerationStatus moderationStatus;

    @Column(name = "moderation_notes", length = 500)
    private String moderationNotes;

    @Column(name = "moderated_by")
    private UUID moderatedBy;

    @Column(name = "moderated_at")
    private Instant moderatedAt;

    @Column(name = "reply_text", length = 2000)
    private String replyText;

    /** PENDING, APPROVED or REJECTED; empty without an answer. */
    @Enumerated(EnumType.STRING)
    @Column(name = "reply_status", length = 16)
    private ReviewModerationStatus replyStatus;

    @Column(name = "reply_notes", length = 500)
    private String replyNotes;

    @Column(name = "replied_at")
    private Instant repliedAt;

    /** Since when it is in the archive. Empty for all others. */
    @Column(name = "valid_to")
    private Instant validTo;

    @Enumerated(EnumType.STRING)
    @Column(name = "ended_by", length = 8)
    private EndedBy endedBy;

    @Enumerated(EnumType.STRING)
    @Column(name = "status_before", length = 32)
    private ReviewModerationStatus statusBefore;

    @Column(name = "erased_at")
    private Instant erasedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    protected Review() {
        // for JPA
    }

    public static Review create(CompletedBooking booking, int rating, String comment, int maxCommentLength, Instant now) {
        Objects.requireNonNull(booking.bookingId());
        Objects.requireNonNull(booking.activityId());
        Objects.requireNonNull(booking.customerId());

        if (rating < 1 || rating > 5) {
            throw ReviewDomainException.invalidRating(rating);
        }

        if (comment != null && comment.length() > maxCommentLength) {
            throw ReviewDomainException.commentTooLong(maxCommentLength);
        }

        Review review = new Review();
        review.id = UUID.randomUUID();
        review.bookingId = booking.bookingId();
        review.activityId = booking.activityId();
        review.userId = booking.customerId();
        review.providerId = booking.providerId();
        review.activityTitle = booking.activityTitle();
        review.outingAt = booking.startAt();
        review.rating = rating;
        review.comment = comment == null || comment.isBlank() ? null : comment.strip();
        review.moderationStatus = ReviewModerationStatus.PENDING;
        review.createdAt = now;
        review.updatedAt = now;
        return review;
    }

    public void moderate(ReviewModerationStatus newStatus, UUID moderatorId, String notes, Instant now) {
        if (newStatus == null) {
            throw new ReviewDomainException("Moderation status cannot be null");
        }
        if (!moderationStatus.canTransitionTo(newStatus)) {
            throw ReviewDomainException.illegalTransition(moderationStatus, newStatus);
        }
        this.moderationStatus = newStatus;
        this.moderatedBy = moderatorId;
        this.moderationNotes = notes;
        this.moderatedAt = now;
        this.updatedAt = now;
    }

    /** One answer, for a review that everybody can read. A refused answer cannot be replaced. */
    public void reply(String text, Instant now) {
        if (replyText != null) {
            throw ReviewDomainException.alreadyAnswered();
        }
        if (!isPublic()) {
            throw new ReviewDomainException("Only a published review can be answered");
        }
        this.replyText = text.strip();
        this.replyStatus = ReviewModerationStatus.PENDING;
        this.repliedAt = now;
        this.updatedAt = now;
    }

    public void moderateReply(ReviewModerationStatus newStatus, String notes, Instant now) {
        // The words of an archived review are not for moderators, and would be public once it is restored.
        if (isDeleted() || replyStatus == null || newStatus == null || !replyStatus.canTransitionTo(newStatus)) {
            throw ReviewDomainException.illegalTransition(replyStatus, newStatus);
        }
        this.replyStatus = newStatus;
        this.replyNotes = notes;
        this.updatedAt = now;
    }

    /** To the archive: nobody but a super administrator sees it any more. The booking cannot be reviewed again. */
    public void end(EndedBy by, Instant now) {
        if (isDeleted()) {
            throw new IllegalStateException("Review " + id + " has already ended");
        }
        this.statusBefore = moderationStatus;
        this.moderationStatus = ReviewModerationStatus.DELETED;
        this.endedBy = by;
        this.validTo = now;
        this.updatedAt = now;
    }

    /** As it was: what staff had accepted is public again. */
    public void restore(Instant now) {
        if (!isDeleted()) {
            throw ReviewDomainException.notEnded();
        }
        if (erasedAt != null) {
            throw ReviewDomainException.erased();
        }
        this.moderationStatus = statusBefore;
        this.statusBefore = null;
        this.endedBy = null;
        this.validTo = null;
        this.updatedAt = now;
    }

    /** Nothing that anybody wrote stays. */
    public void erase(Instant now) {
        if (!isDeleted()) {
            throw new IllegalStateException("Review " + id + " has not ended");
        }
        this.statusBefore = null;
        this.rating = null;
        this.comment = null;
        this.moderationNotes = null;
        this.replyText = null;
        this.replyStatus = null;
        this.replyNotes = null;
        this.repliedAt = null;
        this.erasedAt = now;
        this.updatedAt = now;
    }

    public boolean isDeleted() {
        return moderationStatus == ReviewModerationStatus.DELETED;
    }

    public boolean isAbout(UUID candidateProviderId) {
        return candidateProviderId.equals(providerId);
    }

    /** The answer, once everybody may read it. */
    public String getPublicReply() {
        return isPublic() && replyStatus == ReviewModerationStatus.APPROVED ? replyText : null;
    }

    public boolean isOwnedBy(UUID candidateUserId) {
        return userId.equals(candidateUserId);
    }

    public boolean isPublic() {
        return moderationStatus.isPublic();
    }

    public Instant getValidTo() {
        return validTo;
    }

    public EndedBy getEndedBy() {
        return endedBy;
    }

    public ReviewModerationStatus getStatusBefore() {
        return statusBefore;
    }

    public Instant getErasedAt() {
        return erasedAt;
    }

    public UUID getId() {
        return id;
    }

    public UUID getBookingId() {
        return bookingId;
    }

    public UUID getActivityId() {
        return activityId;
    }

    public UUID getUserId() {
        return userId;
    }

    public UUID getProviderId() {
        return providerId;
    }

    public String getActivityTitle() {
        return activityTitle;
    }

    public Instant getOutingAt() {
        return outingAt;
    }

    public Integer getRating() {
        return rating;
    }

    public String getReplyText() {
        return replyText;
    }

    public ReviewModerationStatus getReplyStatus() {
        return replyStatus;
    }

    public String getReplyNotes() {
        return replyNotes;
    }

    public Instant getRepliedAt() {
        return repliedAt;
    }

    public String getComment() {
        return comment;
    }

    public ReviewModerationStatus getModerationStatus() {
        return moderationStatus;
    }

    public String getModerationNotes() {
        return moderationNotes;
    }

    public UUID getModeratedBy() {
        return moderatedBy;
    }

    public Instant getModeratedAt() {
        return moderatedAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public long getVersion() {
        return version;
    }
}
