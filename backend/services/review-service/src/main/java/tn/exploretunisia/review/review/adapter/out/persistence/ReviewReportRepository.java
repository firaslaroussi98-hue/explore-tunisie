package tn.exploretunisia.review.review.adapter.out.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import tn.exploretunisia.review.review.domain.ReportStatus;
import tn.exploretunisia.review.review.domain.ReportTarget;
import tn.exploretunisia.review.review.domain.ReviewReport;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface ReviewReportRepository extends JpaRepository<ReviewReport, UUID> {

    List<ReviewReport> findByReviewIdInAndStatusOrderByCreatedAt(Collection<UUID> reviewIds, ReportStatus status);

    /** Reporting the same thing again changes nothing, whatever staff decided. */
    @Modifying
    @Query(nativeQuery = true, value = """
            INSERT INTO review_report (id, review_id, reporter_id, target, status, reason, created_at)
            VALUES (:id, :reviewId, :reporterId, :target, 'OPEN', :reason, :now) ON CONFLICT DO NOTHING""")
    int saveOnce(UUID id, UUID reviewId, UUID reporterId, String target, String reason, Instant now);

    /** @return how many waited; of two decisions at the same moment, one finds none */
    @Modifying
    @Query("update ReviewReport r set r.status = :decision where r.reviewId = :reviewId and r.target = :target and r.status = 'OPEN'")
    int close(UUID reviewId, ReportTarget target, ReportStatus decision);
}
