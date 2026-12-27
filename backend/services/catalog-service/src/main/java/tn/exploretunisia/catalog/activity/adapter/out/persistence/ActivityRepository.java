package tn.exploretunisia.catalog.activity.adapter.out.persistence;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import tn.exploretunisia.catalog.activity.domain.Activity;
import tn.exploretunisia.catalog.activity.domain.ActivityStatus;

import java.util.Optional;
import java.util.UUID;

public interface ActivityRepository extends JpaRepository<Activity, UUID> {

    boolean existsBySlug(String slug);

    Page<Activity> findByProviderId(UUID providerId, Pageable pageable);

    long countByCategoryIdAndStatus(UUID categoryId, ActivityStatus status);

    long countByDestinationIdAndStatus(UUID destinationId, ActivityStatus status);

    Page<Activity> findByStatus(ActivityStatus status, Pageable pageable);

    /** Every change of an activity, its revision or its photos starts here, so they never overlap. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from Activity a where a.id = :id")
    Optional<Activity> lock(UUID id);

    /** First versions and changes alike, oldest first. */
    @Query(value = """
            select a from Activity a join ActivityRevision r on r.activityId = a.id
             where r.status = tn.exploretunisia.catalog.activity.domain.RevisionStatus.PENDING_REVIEW
             order by r.submittedAt""",
            countQuery = """
            select count(r) from ActivityRevision r
             where r.status = tn.exploretunisia.catalog.activity.domain.RevisionStatus.PENDING_REVIEW""")
    Page<Activity> findWaitingForReview(Pageable pageable);
}
