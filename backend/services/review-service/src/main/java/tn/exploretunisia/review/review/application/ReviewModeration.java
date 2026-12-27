package tn.exploretunisia.review.review.application;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.exploretunisia.commons.audit.AuditRecorder;
import tn.exploretunisia.commons.error.ResourceNotFoundException;
import tn.exploretunisia.commons.security.CurrentPrincipal;
import tn.exploretunisia.commons.web.PageResponse;
import tn.exploretunisia.review.review.adapter.in.web.dto.StaffReviewResponse;
import tn.exploretunisia.review.review.adapter.out.persistence.ReviewReportRepository;
import tn.exploretunisia.review.review.adapter.out.persistence.ReviewRepository;
import tn.exploretunisia.review.review.application.event.ReviewEventTypes;
import tn.exploretunisia.review.review.domain.ReportStatus;
import tn.exploretunisia.review.review.domain.ReportTarget;
import tn.exploretunisia.review.review.domain.Review;
import tn.exploretunisia.review.review.domain.ReviewDomainException;
import tn.exploretunisia.review.review.domain.ReviewModerationStatus;
import tn.exploretunisia.review.review.domain.ReviewReport;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/** Decisions of the staff. Each one is in the audit log, in the same transaction. */
@Service
public class ReviewModeration {

    private static final String TARGET = "Review";

    private final ReviewRepository reviews;
    private final ReviewReportRepository reports;
    private final ReviewEvents events;
    private final AuditRecorder audit;
    private final CurrentPrincipal currentPrincipal;
    private final Clock clock;

    public ReviewModeration(ReviewRepository reviews, ReviewReportRepository reports, ReviewEvents events,
                            AuditRecorder audit, CurrentPrincipal currentPrincipal, Clock clock) {
        this.reviews = reviews;
        this.reports = reports;
        this.events = events;
        this.audit = audit;
        this.currentPrincipal = currentPrincipal;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public PageResponse<StaffReviewResponse> listPending(Pageable pageable) {
        return page(reviews.findByModerationStatusOrderByCreatedAtAscId(ReviewModerationStatus.PENDING, pageable));
    }

    @Transactional(readOnly = true)
    public PageResponse<StaffReviewResponse> listPendingReplies(Pageable pageable) {
        return page(reviews.findWithWaitingReply(pageable));
    }

    @Transactional(readOnly = true)
    public PageResponse<StaffReviewResponse> listReported(Pageable pageable) {
        return page(reviews.findReported(pageable));
    }

    @Transactional(readOnly = true)
    public PageResponse<StaffReviewResponse> listRefused(Pageable pageable) {
        return page(reviews.findRefused(pageable));
    }

    /** On purpose not the same request as the first decision: a page that was open for a while cannot do this by mistake. */
    @Transactional
    public StaffReviewResponse publishLater(UUID reviewId, ReportTarget target, String reason) {
        Review review = require(reviewId);
        boolean words = target == ReportTarget.REVIEW;
        ReviewModerationStatus current = words ? review.getModerationStatus() : review.getReplyStatus();
        if (current != ReviewModerationStatus.REJECTED) {
            throw ReviewDomainException.illegalTransition(current, ReviewModerationStatus.APPROVED);
        }
        audit.record(words ? "REVIEW_PUBLISHED_LATER" : "REVIEW_REPLY_PUBLISHED_LATER", TARGET, reviewId, null);
        if (words) {
            return view(changeReview(review, ReviewModerationStatus.APPROVED, reason));
        }
        review.moderateReply(ReviewModerationStatus.APPROVED, reason, Instant.now(clock));
        return view(reviews.saveAndFlush(review));
    }

    @Transactional
    public StaffReviewResponse moderate(UUID reviewId, ReviewModerationStatus status, String notes) {
        Review review = require(reviewId);
        requirePending(review.getModerationStatus(), status);
        audit.record("REVIEW_" + status, TARGET, reviewId, null);
        return view(changeReview(review, status, notes));
    }

    @Transactional
    public StaffReviewResponse moderateReply(UUID reviewId, ReviewModerationStatus status, String notes) {
        Review review = require(reviewId);
        requirePending(review.getReplyStatus(), status);
        review.moderateReply(status, notes, Instant.now(clock));
        audit.record("REVIEW_REPLY_" + status, TARGET, reviewId, null);
        return view(reviews.saveAndFlush(review));
    }

    /** One decision for the reports that were read, about the same words. */
    @Transactional
    public StaffReviewResponse decideReports(UUID reviewId, ReportTarget target, List<UUID> reportIds, boolean remove, String notes) {
        Review review = require(reviewId);
        // The words of an archived review are not for moderators.
        if (review.isDeleted() || reports.close(reviewId, target, reportIds, remove ? ReportStatus.REMOVED : ReportStatus.KEPT) == 0) {
            throw ReviewDomainException.nothingReported();
        }
        String about = target == ReportTarget.REVIEW ? "REVIEW" : "REVIEW_REPLY";
        audit.record(about + (remove ? "_REMOVED" : "_REPORTS_KEPT"), TARGET, reviewId, null);
        if (remove && target == ReportTarget.REVIEW) {
            changeReview(review, ReviewModerationStatus.REJECTED, notes);
        } else if (remove) {
            review.moderateReply(ReviewModerationStatus.REJECTED, notes, Instant.now(clock));
            reviews.saveAndFlush(review);
        }
        return view(review);
    }

    /** A page that was open for a while must not overturn a colleague: what is published goes only through a report. */
    private static void requirePending(ReviewModerationStatus current, ReviewModerationStatus wanted) {
        if (current != ReviewModerationStatus.PENDING) {
            throw ReviewDomainException.illegalTransition(current, wanted);
        }
    }

    private Review changeReview(Review review, ReviewModerationStatus status, String notes) {
        review.moderate(status, currentPrincipal.userId(), notes, Instant.now(clock));
        Review saved = reviews.saveAndFlush(review);
        events.publish(status == ReviewModerationStatus.APPROVED ? ReviewEventTypes.REVIEW_APPROVED
                : ReviewEventTypes.REVIEW_REJECTED, saved);
        return saved;
    }

    private Review require(UUID reviewId) {
        Review review = reviews.findById(reviewId).orElseThrow(() -> new ResourceNotFoundException("Review", reviewId));
        if (review.isOwnedBy(currentPrincipal.userId())
                || review.getProviderId() != null && currentPrincipal.actsFor(review.getProviderId())) {
            throw ReviewDomainException.ownDecision();
        }
        return review;
    }

    private StaffReviewResponse view(Review review) {
        return StaffReviewResponse.from(review,
                reports.findByReviewIdInAndStatusOrderByCreatedAt(List.of(review.getId()), ReportStatus.OPEN));
    }

    private PageResponse<StaffReviewResponse> page(Page<Review> page) {
        Map<UUID, List<ReviewReport>> open = reports.findByReviewIdInAndStatusOrderByCreatedAt(
                        page.map(Review::getId).getContent(), ReportStatus.OPEN).stream()
                .collect(Collectors.groupingBy(ReviewReport::getReviewId));
        return PageResponse.of(page.getContent().stream()
                        .map(review -> StaffReviewResponse.from(review, open.getOrDefault(review.getId(), List.of()))).toList(),
                page.getNumber(), page.getSize(), page.getTotalElements());
    }
}
