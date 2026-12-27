package tn.exploretunisia.review.review.application;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Limit;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionOperations;
import tn.exploretunisia.commons.audit.AuditRecorder;
import tn.exploretunisia.commons.error.ResourceNotFoundException;
import tn.exploretunisia.commons.event.ProcessedEvents;
import tn.exploretunisia.commons.history.ArchivePeriod;
import tn.exploretunisia.commons.security.CurrentPrincipal;
import tn.exploretunisia.commons.web.PageResponse;
import tn.exploretunisia.review.review.adapter.in.web.dto.ArchivedReviewResponse;
import tn.exploretunisia.review.review.adapter.out.persistence.AccountClosures;
import tn.exploretunisia.review.review.adapter.out.persistence.ReviewReportRepository;
import tn.exploretunisia.review.review.adapter.out.persistence.ReviewRepository;
import tn.exploretunisia.review.review.application.event.ReviewEventTypes;
import tn.exploretunisia.review.review.domain.EndedBy;
import tn.exploretunisia.review.review.domain.Review;
import tn.exploretunisia.review.review.domain.ReviewDomainException;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

/** Reviews that left the site: taken back by their authors, or of accounts that are closed. */
@Service
public class ReviewArchive {

    private static final Logger log = LoggerFactory.getLogger(ReviewArchive.class);
    private static final Limit BATCH = Limit.of(100);
    private static final String TARGET = "Review";

    private final ReviewRepository reviews;
    private final ReviewReportRepository reports;
    private final AccountClosures accounts;
    private final ReviewEvents events;
    private final ProcessedEvents processed;
    private final AuditRecorder audit;
    private final CurrentPrincipal currentPrincipal;
    private final TransactionOperations transaction;
    private final Clock clock;
    private final ArchivePeriod period;

    ReviewArchive(ReviewRepository reviews, ReviewReportRepository reports, AccountClosures accounts, ReviewEvents events,
                  ProcessedEvents processed, AuditRecorder audit, CurrentPrincipal currentPrincipal, TransactionOperations transaction,
                  Clock clock, ArchivePeriod period) {
        this.reviews = reviews;
        this.reports = reports;
        this.accounts = accounts;
        this.events = events;
        this.processed = processed;
        this.audit = audit;
        this.currentPrincipal = currentPrincipal;
        this.transaction = transaction;
        this.clock = clock;
        this.period = period;
    }

    @Transactional(readOnly = true)
    public PageResponse<ArchivedReviewResponse> list(Pageable pageable) {
        Page<Review> found = reviews.findByValidToNotNullOrderByValidToDescId(pageable);
        return PageResponse.of(found.map(review -> ArchivedReviewResponse.from(review,
                        review.getErasedAt() == null ? period.until(review.getValidTo()) : null)).getContent(),
                found.getNumber(), found.getSize(), found.getTotalElements());
    }

    /** One that left with its account comes back only with it. */
    @Transactional
    public void restore(UUID reviewId, String reason) {
        Review review = reviews.findById(reviewId).orElseThrow(() -> new ResourceNotFoundException(TARGET, reviewId));
        if (review.isOwnedBy(currentPrincipal.userId())
                || review.getProviderId() != null && currentPrincipal.actsFor(review.getProviderId())) {
            throw ReviewDomainException.ownDecision();
        }
        accounts.lock(review.getUserId());
        if (review.getErasedAt() == null && accounts.isClosed(review.getUserId())) {
            throw ReviewDomainException.accountClosed();
        }
        audit.record("REVIEW_RESTORED", TARGET, reviewId, reason);
        restore(review);
    }

    @Transactional
    public void accountClosed(UUID eventId, UUID user, long version) {
        if (changed(eventId, user, true, version)) {
            reviews.findOf(user).stream().filter(review -> !review.isDeleted()).forEach(review -> {
                review.end(EndedBy.ACCOUNT, Instant.now(clock));
                events.publish(ReviewEventTypes.REVIEW_DELETED, reviews.saveAndFlush(review));
            });
        }
    }

    @Transactional
    public void accountRestored(UUID eventId, UUID user, long version) {
        if (changed(eventId, user, false, version)) {
            reviews.findOf(user).stream().filter(review -> review.getEndedBy() == EndedBy.ACCOUNT && review.getErasedAt() == null)
                    .forEach(this::restore);
        }
    }

    /** The archive of this person ends too, also what they had taken back only yesterday. */
    @Transactional
    public void accountErased(UUID eventId, UUID user, long version) {
        if (changed(eventId, user, true, version)) {
            for (Review review : reviews.findOf(user)) {
                if (!review.isDeleted()) {
                    review.end(EndedBy.ACCOUNT, Instant.now(clock));
                }
                erase(review);
            }
            reports.forget(user);
        }
    }

    @Scheduled(fixedDelayString = "${etx.archive.erase-interval:PT1H}", initialDelayString = "${etx.archive.erase-interval:PT1H}")
    public void eraseOld() {
        Instant before = period.endedBefore(Instant.now(clock));
        for (UUID id : reviews.findToErase(before, BATCH)) {
            try {
                transaction.executeWithoutResult(status -> reviews.findById(id)
                        // It may have been restored since the list was read.
                        .filter(review -> review.isDeleted() && !review.getValidTo().isAfter(before)).ifPresent(this::erase));
            } catch (RuntimeException ex) {
                log.error("Review {} could not be erased, the next run tries again", id, ex);
            }
        }
    }

    private boolean changed(UUID eventId, UUID user, boolean closed, long version) {
        if (!processed.isNew(eventId)) {
            return false;
        }
        accounts.lock(user);
        return accounts.save(user, closed, version);
    }

    private void restore(Review review) {
        review.restore(Instant.now(clock));
        events.publish(ReviewEventTypes.REVIEW_RESTORED, reviews.saveAndFlush(review));
    }

    private void erase(Review review) {
        if (review.getErasedAt() == null) {
            review.erase(Instant.now(clock));
            reviews.saveAndFlush(review);
        }
    }
}
