package tn.exploretunisia.review.review.domain;

import org.junit.jupiter.api.Test;

import java.time.Duration;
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
            new CompletedBooking(bookingId, activityId, UUID.randomUUID(), userId, "Kayak", now, now),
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
            booking(),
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
            booking(),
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
            booking(),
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
            booking(),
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
            booking(),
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
            booking(),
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
            booking(),
            5,
            content,
            2000,
            Instant.now()
        ))
            .isInstanceOf(ReviewDomainException.class)
            .hasMessageContaining("Comment exceeds maximum length of 2000 characters");
    }

    @Test
    void anAnswerIsForAPublishedReviewAndOnlyOnce() {
        var now = Instant.now();
        var review = Review.create(booking(), 4, "Good", 2000, now);
        assertThatThrownBy(() -> review.reply("Thanks", now)).isInstanceOf(ReviewDomainException.class);

        review.moderate(ReviewModerationStatus.APPROVED, UUID.randomUUID(), null, now);
        review.reply("Thanks", now);
        assertThat(review.getPublicReply()).as("before staff approve it").isNull();

        review.moderateReply(ReviewModerationStatus.APPROVED, null, now);
        assertThat(review.getPublicReply()).isEqualTo("Thanks");
        assertThatThrownBy(() -> review.reply("Again", now)).hasMessageContaining("already has an answer");

        review.moderate(ReviewModerationStatus.REJECTED, UUID.randomUUID(), null, now);
        assertThat(review.getPublicReply()).as("goes offline with its review").isNull();
    }

    @Test
    void anArchivedReviewComesBackAsItWasUntilItIsErased() {
        var now = Instant.now();
        var review = Review.create(booking(), 4, "Good", 2000, now);
        review.moderate(ReviewModerationStatus.APPROVED, UUID.randomUUID(), "Notes", now);
        review.reply("Thanks", now);

        review.end(EndedBy.AUTHOR, now);
        assertThat(review.isPublic()).isFalse();
        assertThat(review.getPublicReply()).isNull();
        assertThatThrownBy(() -> review.end(EndedBy.ACCOUNT, now)).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> review.moderateReply(ReviewModerationStatus.APPROVED, null, now)).isInstanceOf(ReviewDomainException.class);
        review.restore(now);
        assertThat(review.isPublic()).isTrue();
        assertThat(review.getValidTo()).isNull();
        assertThatThrownBy(() -> review.restore(now)).isInstanceOf(ReviewDomainException.class);
        assertThatThrownBy(() -> review.erase(now)).isInstanceOf(IllegalStateException.class);

        review.end(EndedBy.AUTHOR, now);
        review.erase(now);
        assertThatThrownBy(() -> review.restore(now)).isInstanceOf(ReviewDomainException.class);
        assertThat(review.getRating()).isNull();
        assertThat(review.getComment()).isNull();
        assertThat(review.getReplyText()).isNull();
        assertThat(review.getModerationNotes()).isNull();
        for (ReviewModerationStatus status : ReviewModerationStatus.values()) {
            assertThatThrownBy(() -> review.moderate(status, UUID.randomUUID(), null, now)).as("%s", status)
                    .isInstanceOf(ReviewDomainException.class);
        }
    }

    @Test
    void theTimeForAReviewStartsWhenTheSessionEnds() {
        Instant end = Instant.parse("2026-11-07T12:00:00Z");
        Duration month = Duration.ofDays(30);
        var booking = new CompletedBooking(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                "Kayak", end.minusSeconds(3600), end);

        assertThat(booking.isOpen(month, end.plus(month))).isTrue();
        assertThat(booking.isOpen(month, end.plus(month).plusSeconds(1))).isFalse();
        assertThat(new CompletedBooking(UUID.randomUUID(), UUID.randomUUID(), null, UUID.randomUUID(), null, null, null)
                .isOpen(month, end)).as("from before the end was copied").isFalse();
    }

    private static CompletedBooking booking() {
        Instant now = Instant.now();
        return new CompletedBooking(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), "Kayak", now, now);
    }
}
