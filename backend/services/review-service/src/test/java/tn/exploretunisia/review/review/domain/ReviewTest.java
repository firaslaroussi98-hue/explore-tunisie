package tn.exploretunisia.review.review.domain;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ReviewTest {

    @Test
    void shouldCreateReviewWithValidData() {
        var now = Instant.now();
        var bookingId = UUID.fromString("b1234567-1234-1234-1234-123456789012");
        var activityId = UUID.fromString("a1234567-1234-1234-1234-123456789012");
        var userId = UUID.fromString("c1234567-1234-1234-1234-123456789012");
        var review = Review.create(
            bookingId,
            activityId,
            userId,
            5,
            "Excellent experience!",
            2000,
            now
        );

        assertThat(review.getRating()).isEqualTo(5);
        assertThat(review.getComment()).isEqualTo("Excellent experience!");
        assertThat(review.getModerationStatus()).isEqualTo(ReviewModerationStatus.PENDING);
        assertThat(review.getBookingId()).isEqualTo(bookingId);
        assertThat(review.getActivityId()).isEqualTo(activityId);
        assertThat(review.getUserId()).isEqualTo(userId);
        assertThat(review.getCreatedAt()).isEqualTo(now);
    }

    @Test
    void shouldRejectRatingBelowOne() {
        assertThatThrownBy(() -> Review.create(
            UUID.randomUUID(),
            UUID.randomUUID(),
            UUID.randomUUID(),
            0,
            "Bad",
            2000,
            Instant.now()
        ))
            .isInstanceOf(ReviewDomainException.class)
            .hasMessageContaining("Rating must be between 1 and 5");
    }

    @Test
    void shouldRejectRatingAboveFive() {
        assertThatThrownBy(() -> Review.create(
            UUID.randomUUID(),
            UUID.randomUUID(),
            UUID.randomUUID(),
            6,
            "Perfect",
            2000,
            Instant.now()
        ))
            .isInstanceOf(ReviewDomainException.class)
            .hasMessageContaining("Rating must be between 1 and 5");
    }

    @Test
    void shouldModerateReviewToApproved() {
        var now = Instant.now();
        var review = Review.create(
            UUID.randomUUID(),
            UUID.randomUUID(),
            UUID.randomUUID(),
            5,
            "Great",
            2000,
            now
        );

        var moderatorId = UUID.randomUUID();
        review.moderate(ReviewModerationStatus.APPROVED, moderatorId, "Approved", now.plusSeconds(10));

        assertThat(review.getModerationStatus()).isEqualTo(ReviewModerationStatus.APPROVED);
        assertThat(review.getModeratedBy()).isEqualTo(moderatorId);
        assertThat(review.getModerationNotes()).isEqualTo("Approved");
        assertThat(review.isPublic()).isTrue();
    }

    @Test
    void shouldModerateReviewToRejected() {
        var now = Instant.now();
        var review = Review.create(
            UUID.randomUUID(),
            UUID.randomUUID(),
            UUID.randomUUID(),
            1,
            "Spam",
            2000,
            now
        );

        var moderatorId = UUID.randomUUID();
        review.moderate(ReviewModerationStatus.REJECTED, moderatorId, "Contains inappropriate content", now.plusSeconds(10));

        assertThat(review.getModerationStatus()).isEqualTo(ReviewModerationStatus.REJECTED);
        assertThat(review.getModeratedBy()).isEqualTo(moderatorId);
        assertThat(review.getModerationNotes()).isEqualTo("Contains inappropriate content");
        assertThat(review.isPublic()).isFalse();
    }

    @Test
    void shouldNotReModerateAlreadyApprovedReview() {
        var now = Instant.now();
        var review = Review.create(
            UUID.randomUUID(),
            UUID.randomUUID(),
            UUID.randomUUID(),
            5,
            "Great",
            2000,
            now
        );

        review.moderate(ReviewModerationStatus.APPROVED, UUID.randomUUID(), "Approved", now.plusSeconds(10));

        assertThatThrownBy(() -> review.moderate(ReviewModerationStatus.APPROVED, UUID.randomUUID(), "Again", now.plusSeconds(20)))
            .isInstanceOf(ReviewDomainException.class)
            .hasMessageContaining("Cannot transition from APPROVED to APPROVED");
    }

    @Test
    void shouldAllowCommentUpTo2000Characters() {
        var content = "A".repeat(2000);
        var now = Instant.now();
        var review = Review.create(
            UUID.randomUUID(),
            UUID.randomUUID(),
            UUID.randomUUID(),
            5,
            content,
            2000,
            now
        );

        assertThat(review.getComment()).hasSize(2000);
    }

    @Test
    void shouldRejectCommentOver2000Characters() {
        var content = "A".repeat(2001);

        assertThatThrownBy(() -> Review.create(
            UUID.randomUUID(),
            UUID.randomUUID(),
            UUID.randomUUID(),
            5,
            content,
            2000,
            Instant.now()
        ))
            .isInstanceOf(ReviewDomainException.class)
            .hasMessageContaining("Comment exceeds maximum length of 2000 characters");
    }
}