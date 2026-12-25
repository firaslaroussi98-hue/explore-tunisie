package tn.exploretunisia.review.review.adapter.out.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.exploretunisia.review.review.domain.ReviewReport;

import java.util.List;
import java.util.UUID;

public interface ReviewReportRepository extends JpaRepository<ReviewReport, UUID> {

    List<ReviewReport> findByReviewIdOrderByCreatedAtDesc(UUID reviewId);

    boolean existsByReviewIdAndReporterId(UUID reviewId, UUID reporterId);

    long countByReviewId(UUID reviewId);
}
