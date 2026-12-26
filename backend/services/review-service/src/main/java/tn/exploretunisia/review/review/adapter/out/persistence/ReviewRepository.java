package tn.exploretunisia.review.review.adapter.out.persistence;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import tn.exploretunisia.review.review.domain.Review;
import tn.exploretunisia.review.review.domain.ReviewModerationStatus;

import java.util.Optional;
import java.util.UUID;

public interface ReviewRepository extends JpaRepository<Review, UUID> {

    /** @param average empty without reviews */
    record Summary(Double average, long total) {
    }

    Optional<Review> findByBookingId(UUID bookingId);

    boolean existsByBookingId(UUID bookingId);

    Page<Review> findByActivityIdAndModerationStatusOrderByCreatedAtDescId(
            UUID activityId, ReviewModerationStatus status, Pageable pageable);

    Page<Review> findByProviderIdAndModerationStatusOrderByCreatedAtDescId(
            UUID providerId, ReviewModerationStatus status, Pageable pageable);

    Page<Review> findByUserIdAndModerationStatusNotOrderByCreatedAtDescId(
            UUID userId, ReviewModerationStatus status, Pageable pageable);

    Page<Review> findByModerationStatusOrderByCreatedAtAscId(ReviewModerationStatus status, Pageable pageable);

    @Query("select r from Review r where r.moderationStatus = 'APPROVED' and r.replyStatus = 'PENDING' order by r.repliedAt, r.id")
    Page<Review> findWithWaitingReply(Pageable pageable);

    /** Only what is still online: a report about anything else needs no decision. */
    @Query("""
            select r from Review r where r.moderationStatus = 'APPROVED' and exists (
                select 1 from ReviewReport p where p.reviewId = r.id and p.status = 'OPEN'
                   and (p.target = 'REVIEW' or r.replyStatus = 'APPROVED'))
             order by r.createdAt, r.id""")
    Page<Review> findReported(Pageable pageable);

    @Query("select avg(r.rating), count(r) from Review r where r.activityId = :activityId and r.moderationStatus = 'APPROVED'")
    Summary summaryOfActivity(UUID activityId);

    @Query("select avg(r.rating), count(r) from Review r where r.providerId = :providerId and r.moderationStatus = 'APPROVED'")
    Summary summaryOfProvider(UUID providerId);
}
