package tn.exploretunisia.review.review.application;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.exploretunisia.commons.error.ResourceNotFoundException;
import tn.exploretunisia.commons.event.ProcessedEvents;
import tn.exploretunisia.commons.security.CurrentPrincipal;
import tn.exploretunisia.commons.web.MonthRange;
import tn.exploretunisia.commons.web.PageResponse;
import tn.exploretunisia.review.review.adapter.in.web.dto.BookingReviewResponse;
import tn.exploretunisia.review.review.adapter.in.web.dto.MyReviewResponse;
import tn.exploretunisia.review.review.adapter.in.web.dto.ProviderReviewResponse;
import tn.exploretunisia.review.review.adapter.in.web.dto.PublicReviewResponse;
import tn.exploretunisia.review.review.adapter.in.web.dto.ReviewSummaryResponse;
import tn.exploretunisia.review.review.adapter.out.persistence.AccountClosures;
import tn.exploretunisia.review.review.adapter.out.persistence.CompletedBookingRepository;
import tn.exploretunisia.review.review.adapter.out.persistence.ReviewReportRepository;
import tn.exploretunisia.review.review.adapter.out.persistence.ReviewRepository;
import tn.exploretunisia.review.review.application.event.ReviewEventTypes;
import tn.exploretunisia.review.review.domain.CompletedBooking;
import tn.exploretunisia.review.review.domain.EndedBy;
import tn.exploretunisia.review.review.domain.ReportTarget;
import tn.exploretunisia.review.review.domain.Review;
import tn.exploretunisia.review.review.domain.ReviewDomainException;
import tn.exploretunisia.review.review.domain.ReviewModerationStatus;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Predicate;

/** What travelers, providers and visitors do with reviews. {@link ReviewModeration} is for the staff. */
@Service
public class ReviewService {

    private static final Logger log = LoggerFactory.getLogger(ReviewService.class);
    private static final int MAX_COMMENT_LENGTH = 2000;

    private final ReviewRepository reviews;
    private final ReviewReportRepository reports;
    private final CompletedBookingRepository completedBookings;
    private final AccountClosures accounts;
    private final ReviewEvents events;
    private final ProcessedEvents processed;
    private final CurrentPrincipal currentPrincipal;
    private final Clock clock;
    private final Duration openFor;

    public ReviewService(ReviewRepository reviews, ReviewReportRepository reports,
                         CompletedBookingRepository completedBookings, AccountClosures accounts, ReviewEvents events, ProcessedEvents processed,
                         CurrentPrincipal currentPrincipal, Clock clock, @Value("${etx.review.open-for}") Duration openFor) {
        this.reviews = reviews;
        this.reports = reports;
        this.completedBookings = completedBookings;
        this.accounts = accounts;
        this.events = events;
        this.processed = processed;
        this.currentPrincipal = currentPrincipal;
        this.clock = clock;
        this.openFor = openFor;
    }

    @Transactional
    public MyReviewResponse createReview(UUID bookingId, int rating, String comment) {
        CompletedBooking booking = requireBooking(bookingId);
        if (booking.providerId() != null && currentPrincipal.actsFor(booking.providerId())) {
            throw ReviewDomainException.ownActivity();
        }
        accounts.lock(currentPrincipal.userId());
        if (accounts.isClosed(currentPrincipal.userId())) {
            throw ReviewDomainException.accountClosed();
        }
        if (reviews.existsByBookingId(bookingId)) {
            throw ReviewDomainException.alreadyExists();
        }
        Instant now = Instant.now(clock);
        if (!booking.isOpen(openFor, now)) {
            throw ReviewDomainException.windowClosed();
        }
        Review review;
        try {
            review = reviews.saveAndFlush(Review.create(booking, rating, comment, MAX_COMMENT_LENGTH, now));
        } catch (DataIntegrityViolationException ex) {
            // booking_id is the only business constraint: a concurrent request won the race.
            throw ReviewDomainException.alreadyExists();
        }
        events.publish(ReviewEventTypes.REVIEW_SUBMITTED, review);
        log.info("Review {} created", review.getId());
        return MyReviewResponse.from(review);
    }

    @Transactional(readOnly = true)
    public BookingReviewResponse getReviewForBooking(UUID bookingId) {
        CompletedBooking booking = requireBooking(bookingId);
        Optional<Review> written = reviews.findByBookingId(bookingId);
        return new BookingReviewResponse(booking.activityId(), booking.activityTitle(),
                written.isEmpty() && booking.isOpen(openFor, Instant.now(clock)), booking.reviewUntil(openFor),
                written.filter(review -> !review.isDeleted()).map(MyReviewResponse::from).orElse(null));
    }

    /** Twice is the same as once. */
    @Transactional
    public void deleteReview(UUID reviewId) {
        Review review = require(reviewId, found -> found.isOwnedBy(currentPrincipal.userId()));
        if (review.isDeleted()) {
            return;
        }
        review.end(EndedBy.AUTHOR, Instant.now(clock));
        events.publish(ReviewEventTypes.REVIEW_DELETED, reviews.saveAndFlush(review));
        log.info("Review {} archived by its author", reviewId);
    }

    @Transactional(readOnly = true)
    public PageResponse<MyReviewResponse> listMyReviews(Pageable pageable) {
        return page(reviews.findByUserIdAndModerationStatusNotOrderByCreatedAtDescId(currentPrincipal.userId(),
                ReviewModerationStatus.DELETED, pageable), MyReviewResponse::from);
    }

    @Transactional(readOnly = true)
    public PageResponse<PublicReviewResponse> getReviewsForActivity(UUID activityId, Pageable pageable) {
        return page(reviews.findByActivityIdAndModerationStatusOrderByCreatedAtDescId(activityId,
                ReviewModerationStatus.APPROVED, pageable), PublicReviewResponse::from);
    }

    @Transactional(readOnly = true)
    public PageResponse<PublicReviewResponse> getReviewsForProvider(UUID providerId, Pageable pageable) {
        return page(reviews.findByProviderIdAndModerationStatusOrderByCreatedAtDescId(providerId,
                ReviewModerationStatus.APPROVED, pageable), PublicReviewResponse::from);
    }

    @Transactional(readOnly = true)
    public ReviewSummaryResponse getActivitySummary(UUID activityId) {
        return summary(reviews.summaryOfActivity(activityId));
    }

    @Transactional(readOnly = true)
    public ReviewSummaryResponse getProviderSummary(UUID providerId) {
        return summary(reviews.summaryOfProvider(providerId));
    }

    @Transactional(readOnly = true)
    public PageResponse<ProviderReviewResponse> listForProvider(Pageable pageable) {
        return page(reviews.findByProviderIdAndModerationStatusOrderByCreatedAtDescId(currentPrincipal.providerId(),
                ReviewModerationStatus.APPROVED, pageable), ProviderReviewResponse::from);
    }

    @Transactional(readOnly = true)
    public long countUnanswered() {
        return reviews.countUnanswered(currentPrincipal.providerId());
    }

    @Transactional(readOnly = true)
    public List<ReviewRepository.Month> months(MonthRange range) {
        return reviews.months(currentPrincipal.providerId(), range.start(), range.end());
    }

    /** Of two answers at the same moment, the version of the review refuses the second. */
    @Transactional
    public ProviderReviewResponse reply(UUID reviewId, String text) {
        UUID provider = currentPrincipal.providerId();
        Review review = require(reviewId, found -> found.isAbout(provider) && found.isPublic());
        review.reply(text, Instant.now(clock));
        return ProviderReviewResponse.from(reviews.saveAndFlush(review));
    }

    /** Only what everybody can read can be reported; anything else does not exist. */
    @Transactional
    public void reportReview(UUID reviewId, ReportTarget target, String reason) {
        require(reviewId, target == ReportTarget.REVIEW ? Review::isPublic : found -> found.getPublicReply() != null);
        reports.saveOrReopen(UUID.randomUUID(), reviewId, currentPrincipal.userId(), target.name(), reason.strip(), Instant.now(clock));
        log.info("Review {} reported: {}", reviewId, target);
    }

    /** Called by BookingEventConsumer when a booking is completed, making it eligible for review. */
    @Transactional
    public void onBookingCompleted(UUID eventId, CompletedBooking booking) {
        if (processed.isNew(eventId)) {
            completedBookings.recordCompleted(booking);
        }
    }

    private CompletedBooking requireBooking(UUID bookingId) {
        return completedBookings.find(bookingId, currentPrincipal.userId())
                .orElseThrow(() -> new ResourceNotFoundException("Booking", bookingId));
    }

    private Review require(UUID reviewId, Predicate<Review> mayTouch) {
        return reviews.findById(reviewId).filter(mayTouch)
                .orElseThrow(() -> new ResourceNotFoundException("Review", reviewId));
    }

    private static ReviewSummaryResponse summary(ReviewRepository.Summary found) {
        return new ReviewSummaryResponse(found.average() == null ? 0 : Math.round(found.average() * 100) / 100.0, found.total());
    }

    private static <T> PageResponse<T> page(Page<Review> page, Function<Review, T> view) {
        return PageResponse.of(page.getContent().stream().map(view).toList(), page.getNumber(), page.getSize(),
                page.getTotalElements());
    }
}
