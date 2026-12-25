package tn.exploretunisia.review.review.application;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.exploretunisia.commons.event.EventEnvelope;
import tn.exploretunisia.commons.web.CorrelationIdFilter;
import tn.exploretunisia.commons.web.PageResponse;
import tn.exploretunisia.review.review.adapter.in.web.dto.ReviewResponse;
import tn.exploretunisia.review.review.adapter.in.web.dto.ReviewSummaryResponse;
import tn.exploretunisia.review.review.application.event.ReviewEventPayload;
import tn.exploretunisia.review.review.application.event.ReviewEventTypes;
import tn.exploretunisia.review.review.adapter.out.persistence.ReviewReportRepository;
import tn.exploretunisia.review.review.adapter.out.persistence.ReviewRepository;
import tn.exploretunisia.review.review.domain.Review;
import tn.exploretunisia.review.review.domain.ReviewDomainException;
import tn.exploretunisia.review.review.domain.ReviewEligibility;
import tn.exploretunisia.review.review.domain.ReviewModerationStatus;
import tn.exploretunisia.review.review.domain.ReviewReport;
import tn.exploretunisia.review.shared.client.BookingServiceClient;
import tn.exploretunisia.review.shared.error.ResourceNotFoundException;
import tn.exploretunisia.review.shared.outbox.OutboxRecorder;

import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Review use cases. Users can review completed bookings once; reviews require moderation
 * before publication.
 */
@Service
public class ReviewService {

    private static final Logger log = LoggerFactory.getLogger(ReviewService.class);
    private static final String AGGREGATE_TYPE = "Review";

    private final ReviewRepository reviews;
    private final ReviewReportRepository reports;
    private final BookingServiceClient bookingClient;
    private final OutboxRecorder outbox;
    private final Clock clock;
    private final int maxCommentLength;

    public ReviewService(ReviewRepository reviews,
                         ReviewReportRepository reports,
                         BookingServiceClient bookingClient,
                         OutboxRecorder outbox,
                         Clock clock,
                         @Value("${app.review.max-comment-length:2000}") int maxCommentLength) {
        this.reviews = reviews;
        this.reports = reports;
        this.bookingClient = bookingClient;
        this.outbox = outbox;
        this.clock = clock;
        this.maxCommentLength = maxCommentLength;
    }

    @Transactional
    public ReviewResponse createReview(UUID bookingId, UUID userId, int rating, String comment) {
        // Check if review already exists for this booking
        if (reviews.existsByBookingId(bookingId)) {
            throw new ReviewDomainException("A review already exists for this booking");
        }

        // Verify eligibility with booking service
        ReviewEligibility eligibility = bookingClient.checkEligibility(bookingId, userId);
        eligibility.requireEligible();

        Instant now = Instant.now(clock);
        Review review = Review.create(bookingId, eligibility.activityId(), userId, rating, comment, maxCommentLength, now);
        save(review);

        publish(ReviewEventTypes.REVIEW_SUBMITTED, review);
        log.info("Review {} created for booking {} by user {}", review.getId(), bookingId, userId);

        return ReviewResponse.from(review);
    }

    @Transactional(readOnly = true)
    public PageResponse<ReviewResponse> getReviewsForActivity(UUID activityId, Pageable pageable) {
        Page<Review> page = reviews.findByActivityIdAndModerationStatusOrderByCreatedAtDesc(
                activityId, ReviewModerationStatus.APPROVED, pageable);
        return PageResponse.of(page.getContent().stream().map(ReviewResponse::from).toList(),
                page.getNumber(), page.getSize(), page.getTotalElements());
    }

    @Transactional(readOnly = true)
    public Optional<ReviewResponse> getReviewForBooking(UUID bookingId, UUID userId) {
        Optional<Review> review = reviews.findByBookingId(bookingId);
        if (review.isPresent() && !review.get().isOwnedBy(userId)) {
            throw new AccessDeniedException("Review does not belong to the current user");
        }
        return review.map(ReviewResponse::from);
    }

    @Transactional(readOnly = true)
    public ReviewSummaryResponse getReviewSummary(UUID activityId) {
        Double averageRating = reviews.getAverageRatingForActivity(activityId);
        long totalReviews = reviews.countApprovedReviewsForActivity(activityId);
        return new ReviewSummaryResponse(
                activityId,
                averageRating != null ? Math.round(averageRating * 100.0) / 100.0 : 0.0,
                totalReviews
        );
    }

    @Transactional
    public ReviewResponse moderateReview(UUID reviewId, ReviewModerationStatus newStatus,
                                        UUID moderatorId, String moderatorNotes) {
        Review review = require(reviewId);
        Instant now = Instant.now(clock);
        ReviewModerationStatus previousStatus = review.getModerationStatus();

        review.moderate(newStatus, moderatorId, moderatorNotes, now);
        save(review);

        String eventType = newStatus == ReviewModerationStatus.APPROVED
                ? ReviewEventTypes.REVIEW_APPROVED
                : ReviewEventTypes.REVIEW_REJECTED;
        publish(eventType, review);

        log.info("Review {} moderated from {} to {} by {}", reviewId, previousStatus, newStatus, moderatorId);
        return ReviewResponse.from(review);
    }

    @Transactional
    public void reportReview(UUID reviewId, UUID reporterId, String reason) {
        Review review = require(reviewId);

        // Prevent duplicate reports from the same user
        if (reports.existsByReviewIdAndReporterId(reviewId, reporterId)) {
            log.info("User {} already reported review {}", reporterId, reviewId);
            return; // Idempotent
        }

        ReviewReport report = ReviewReport.create(reviewId, reporterId, reason, Instant.now(clock));
        reports.save(report);

        long reportCount = reports.countByReviewId(reviewId);
        log.info("Review {} reported by user {}. Total reports: {}", reviewId, reporterId, reportCount);
    }

    @Transactional(readOnly = true)
    public PageResponse<ReviewResponse> listPendingReviews(Pageable pageable) {
        Page<Review> page = reviews.findByModerationStatusOrderByCreatedAtAsc(
                ReviewModerationStatus.PENDING, pageable);
        return PageResponse.of(page.getContent().stream().map(ReviewResponse::from).toList(),
                page.getNumber(), page.getSize(), page.getTotalElements());
    }

    @Transactional(readOnly = true)
    public PageResponse<ReviewResponse> listMyReviews(UUID userId, Pageable pageable) {
        Page<Review> page = reviews.findByUserIdOrderByCreatedAtDesc(userId, pageable);
        return PageResponse.of(page.getContent().stream().map(ReviewResponse::from).toList(),
                page.getNumber(), page.getSize(), page.getTotalElements());
    }

    /**
     * Called by BookingEventConsumer when a booking is completed, making it eligible for review.
     */
    @Transactional
    public void onBookingCompleted(UUID bookingId, UUID activityId, UUID userId) {
        log.info("Booking {} completed for activity {} by user {}, now eligible for review",
                bookingId, activityId, userId);
    }

    private Review require(UUID reviewId) {
        return reviews.findById(reviewId)
                .orElseThrow(() -> new ResourceNotFoundException("Review", reviewId));
    }

    private void save(Review review) {
        try {
            reviews.saveAndFlush(review);
        } catch (OptimisticLockingFailureException ex) {
            throw new ReviewDomainException("Review was modified concurrently; please retry");
        } catch (DataIntegrityViolationException ex) {
            if (review.getBookingId() != null) {
                reviews.findByBookingId(review.getBookingId())
                        .ifPresent(ignored -> {
                            throw new ReviewDomainException("A review already exists for this booking");
                        });
            }
            throw ex;
        }
    }

    private void publish(String eventType, Review review) {
        outbox.record(AGGREGATE_TYPE, review.getId().toString(),
                EventEnvelope.of(eventType, 1, review.getId().toString(), MDC.get(CorrelationIdFilter.MDC_KEY),
                        ReviewEventPayload.of(review)));
    }
}
