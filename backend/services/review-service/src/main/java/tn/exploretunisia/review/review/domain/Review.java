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
 * Review aggregate. Users can review completed bookings once; reviews require moderation
 * before publication.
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

    @Column(name = "rating", nullable = false)
    private int rating;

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

    public static Review create(UUID bookingId, UUID activityId, UUID userId, int rating,
                                String comment, int maxCommentLength, Instant now) {
        Objects.requireNonNull(bookingId);
        Objects.requireNonNull(activityId);
        Objects.requireNonNull(userId);

        if (rating < 1 || rating > 5) {
            throw ReviewDomainException.invalidRating(rating);
        }

        if (comment != null && comment.length() > maxCommentLength) {
            throw ReviewDomainException.commentTooLong(maxCommentLength);
        }

        Review review = new Review();
        review.id = UUID.randomUUID();
        review.bookingId = bookingId;
        review.activityId = activityId;
        review.userId = userId;
        review.rating = rating;
        review.comment = comment;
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

    public boolean isOwnedBy(UUID candidateUserId) {
        return userId.equals(candidateUserId);
    }

    public boolean isPublic() {
        return moderationStatus.isPublic();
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

    public int getRating() {
        return rating;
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
