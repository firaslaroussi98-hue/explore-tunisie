package tn.exploretunisia.review.review.adapter.out.persistence;

import org.springframework.data.domain.Limit;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import tn.exploretunisia.review.review.domain.Review;
import tn.exploretunisia.review.review.domain.ReviewModerationStatus;
import tn.exploretunisia.review.review.domain.ReviewReport;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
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

    /** Refused or removed, or published with such an answer; the latest decision first. */
    @Query("""
            select r from Review r where r.moderationStatus = 'REJECTED'
                or (r.moderationStatus = 'APPROVED' and r.replyStatus = 'REJECTED')
             order by r.updatedAt desc, r.id""")
    Page<Review> findRefused(Pageable pageable);

    /** Only what is still online: a report about anything else needs no decision. */
    @Query("""
            select r from Review r where r.moderationStatus = 'APPROVED' and exists (
                select 1 from ReviewReport p where p.reviewId = r.id and p.status = 'OPEN'
                   and (p.target = 'REVIEW' or r.replyStatus = 'APPROVED'))
             order by r.createdAt, r.id""")
    Page<Review> findReported(Pageable pageable);

    @Query("select r from Review r where r.userId = :userId")
    List<Review> findOf(UUID userId);

    Page<Review> findByValidToNotNullOrderByValidToDescId(Pageable pageable);

    /** Those of closed accounts are erased with the account. */
    @Query("select r.id from Review r where r.endedBy = 'AUTHOR' and r.erasedAt is null and r.validTo <= :before order by r.validTo")
    List<UUID> findToErase(Instant before, Limit limit);

    @Query("select count(r) from Review r where r.providerId = :providerId and r.moderationStatus = 'APPROVED' and r.replyStatus is null")
    long countUnanswered(UUID providerId);

    /** @param month such as 2027-05, of the outing */
    interface Month {

        String getMonth();

        long getReviews();

        double getAverageRating();
    }

    @Query(nativeQuery = true, value = """
            SELECT to_char(outing_at AT TIME ZONE 'Africa/Tunis', 'YYYY-MM') AS "month", count(*) AS "reviews",
                   round(avg(rating), 2)::float8 AS "averageRating"
              FROM review
             WHERE provider_id = :providerId AND moderation_status = 'APPROVED' AND outing_at >= :start AND outing_at < :end
             GROUP BY 1 ORDER BY 1""")
    List<Month> months(UUID providerId, OffsetDateTime start, OffsetDateTime end);

    @Query("select avg(r.rating), count(r) from Review r where r.activityId = :activityId and r.moderationStatus = 'APPROVED'")
    Summary summaryOfActivity(UUID activityId);

    @Query("select avg(r.rating), count(r) from Review r where r.providerId = :providerId and r.moderationStatus = 'APPROVED'")
    Summary summaryOfProvider(UUID providerId);
}
