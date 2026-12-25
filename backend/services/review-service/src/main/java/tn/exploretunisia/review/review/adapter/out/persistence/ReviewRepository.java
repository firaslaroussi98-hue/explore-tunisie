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

    Optional<Review> findByBookingId(UUID bookingId);

    Page<Review> findByActivityIdAndModerationStatusOrderByCreatedAtDesc(
            UUID activityId, ReviewModerationStatus status, Pageable pageable);

    Page<Review> findByUserIdOrderByCreatedAtDesc(UUID userId, Pageable pageable);

    Page<Review> findByModerationStatusOrderByCreatedAtAsc(ReviewModerationStatus status, Pageable pageable);

    boolean existsByBookingId(UUID bookingId);

    @Query("SELECT AVG(r.rating) FROM Review r WHERE r.activityId = :activityId AND r.moderationStatus = 'APPROVED'")
    Double getAverageRatingForActivity(UUID activityId);

    @Query("SELECT COUNT(r) FROM Review r WHERE r.activityId = :activityId AND r.moderationStatus = 'APPROVED'")
    long countApprovedReviewsForActivity(UUID activityId);
}
