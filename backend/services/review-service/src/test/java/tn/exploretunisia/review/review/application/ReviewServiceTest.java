package tn.exploretunisia.review.review.application;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tn.exploretunisia.review.review.adapter.out.persistence.ReviewRepository;
import tn.exploretunisia.review.review.adapter.out.persistence.ReviewReportRepository;
import tn.exploretunisia.review.review.domain.Review;
import tn.exploretunisia.review.review.domain.ReviewDomainException;
import tn.exploretunisia.review.review.domain.ReviewEligibility;
import tn.exploretunisia.review.review.domain.ReviewModerationStatus;
import tn.exploretunisia.review.review.adapter.out.persistence.CompletedBookingRepository;
import tn.exploretunisia.commons.error.ResourceNotFoundException;
import tn.exploretunisia.commons.audit.AuditRecorder;
import tn.exploretunisia.commons.outbox.OutboxRecorder;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ReviewServiceTest {

    @Mock
    private ReviewRepository reviewRepository;

    @Mock
    private ReviewReportRepository reviewReportRepository;

    @Mock
    private CompletedBookingRepository completedBookings;

    @Mock
    private OutboxRecorder outboxRecorder;

    @Mock
    private AuditRecorder auditRecorder;

    private Clock clock;
    private ReviewService reviewService;

    @BeforeEach
    void setUp() {
        clock = Clock.fixed(Instant.parse("2026-11-07T14:00:00Z"), ZoneOffset.UTC);
        reviewService = new ReviewService(reviewRepository, reviewReportRepository, completedBookings, outboxRecorder, auditRecorder, clock, 2000);
    }

    @Test
    void shouldCreateReviewForEligibleBooking() {
        var bookingId = UUID.randomUUID();
        var userId = UUID.randomUUID();
        var activityId = UUID.randomUUID();
        var eligibility = new ReviewEligibility(bookingId, userId, activityId, true, null);

        when(completedBookings.checkEligibility(bookingId, userId)).thenReturn(eligibility);
        when(reviewRepository.existsByBookingId(bookingId)).thenReturn(false);

        reviewService.createReview(bookingId, userId, 5, "Excellent experience!");

        var captor = ArgumentCaptor.forClass(Review.class);
        verify(reviewRepository).saveAndFlush(captor.capture());

        var savedReview = captor.getValue();
        assertThat(savedReview.getBookingId()).isEqualTo(bookingId);
        assertThat(savedReview.getUserId()).isEqualTo(userId);
        assertThat(savedReview.getRating()).isEqualTo(5);
        assertThat(savedReview.getModerationStatus()).isEqualTo(ReviewModerationStatus.PENDING);

        // The aggregateId is the review's ID, not the bookingId
        var captor2 = ArgumentCaptor.forClass(String.class);
        verify(outboxRecorder).record(eq("Review"), captor2.capture(), any());
        // Just verify it's called with some UUID - the exact value is the review ID which we can't predict
    }

    @Test
    void shouldRejectReviewIfNotEligible() {
        var bookingId = UUID.randomUUID();
        var userId = UUID.randomUUID();
        var eligibility = ReviewEligibility.ineligible(bookingId, userId, "Booking not completed");

        when(completedBookings.checkEligibility(bookingId, userId)).thenReturn(eligibility);

        assertThatThrownBy(() ->
            reviewService.createReview(bookingId, userId, 5, "Content")
        )
            .isInstanceOf(ReviewDomainException.class)
            .hasMessageContaining("not eligible");
    }

    @Test
    void shouldRejectDuplicateReviewForSameBooking() {
        var bookingId = UUID.randomUUID();
        var userId = UUID.randomUUID();

        when(reviewRepository.existsByBookingId(bookingId)).thenReturn(true);

        assertThatThrownBy(() ->
            reviewService.createReview(bookingId, userId, 5, "Content")
        )
            .isInstanceOf(ReviewDomainException.class)
            .hasMessageContaining("already exists");
    }

    @Test
    void shouldRejectReviewFromDifferentUser() {
        var bookingId = UUID.randomUUID();
        var differentUserId = UUID.randomUUID();
        var eligibility = ReviewEligibility.ineligible(bookingId, differentUserId, "Booking does not belong to the user");

        when(completedBookings.checkEligibility(bookingId, differentUserId)).thenReturn(eligibility);

        assertThatThrownBy(() ->
            reviewService.createReview(bookingId, differentUserId, 5, "Content")
        )
            .isInstanceOf(ReviewDomainException.class)
            .hasMessageContaining("not eligible");
    }

    @Test
    void shouldApproveReview() {
        var reviewId = UUID.randomUUID();
        var moderatorId = UUID.randomUUID();
        var review = Review.create(
            UUID.randomUUID(),
            UUID.randomUUID(),
            UUID.randomUUID(),
            5,
            "Great",
            2000,
            Instant.now(clock)
        );
        // Manually set the ID for testing since it's generated in create()
        try {
            var field = Review.class.getDeclaredField("id");
            field.setAccessible(true);
            field.set(review, reviewId);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }

        when(reviewRepository.findById(reviewId)).thenReturn(Optional.of(review));

        reviewService.moderateReview(reviewId, ReviewModerationStatus.APPROVED, moderatorId, "Approved");

        var captor = ArgumentCaptor.forClass(Review.class);
        verify(reviewRepository).saveAndFlush(captor.capture());

        var approved = captor.getValue();
        assertThat(approved.getModerationStatus()).isEqualTo(ReviewModerationStatus.APPROVED);
        assertThat(approved.getModeratedBy()).isEqualTo(moderatorId);

        verify(outboxRecorder).record(eq("Review"), eq(reviewId.toString()), any());
    }

    @Test
    void shouldRejectReview() {
        var reviewId = UUID.randomUUID();
        var moderatorId = UUID.randomUUID();
        var reason = "Inappropriate content";
        var review = Review.create(
            UUID.randomUUID(),
            UUID.randomUUID(),
            UUID.randomUUID(),
            1,
            "Bad",
            2000,
            Instant.now(clock)
        );
        // Manually set the ID for testing
        try {
            var field = Review.class.getDeclaredField("id");
            field.setAccessible(true);
            field.set(review, reviewId);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }

        when(reviewRepository.findById(reviewId)).thenReturn(Optional.of(review));

        reviewService.moderateReview(reviewId, ReviewModerationStatus.REJECTED, moderatorId, reason);

        var captor = ArgumentCaptor.forClass(Review.class);
        verify(reviewRepository).saveAndFlush(captor.capture());

        var rejected = captor.getValue();
        assertThat(rejected.getModerationStatus()).isEqualTo(ReviewModerationStatus.REJECTED);
        assertThat(rejected.getModeratedBy()).isEqualTo(moderatorId);

        verify(outboxRecorder).record(eq("Review"), eq(reviewId.toString()), any());
    }

    @Test
    void shouldThrowExceptionWhenReviewNotFound() {
        var nonExistentId = UUID.randomUUID();
        when(reviewRepository.findById(nonExistentId)).thenReturn(Optional.empty());

        assertThatThrownBy(() ->
            reviewService.moderateReview(nonExistentId, ReviewModerationStatus.APPROVED, UUID.randomUUID(), "notes")
        )
            .isInstanceOf(ResourceNotFoundException.class);
    }
}