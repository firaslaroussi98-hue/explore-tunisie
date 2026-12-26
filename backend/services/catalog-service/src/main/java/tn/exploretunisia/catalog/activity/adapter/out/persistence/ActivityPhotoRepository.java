package tn.exploretunisia.catalog.activity.adapter.out.persistence;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import tn.exploretunisia.catalog.activity.domain.ActivityPhoto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface ActivityPhotoRepository extends JpaRepository<ActivityPhoto, UUID> {

    List<ActivityPhoto> findByActivityIdOrderByCreatedAt(UUID activityId);

    long countByActivityId(UUID activityId);

    @Query("""
            select p from ActivityPhoto p where p.createdAt < :before and (p.uploadRemoved = false
                or p.status <> tn.exploretunisia.catalog.activity.domain.ActivityPhoto.Status.READY)
             order by p.createdAt""")
    List<ActivityPhoto> unfinished(Instant before, Limit limit);

    /** In no version that is public or still open. */
    @Query(nativeQuery = true, value = """
            SELECT p.id FROM activity_photo p
             WHERE p.status = 'READY' AND p.created_at < :before AND NOT EXISTS (
                   SELECT 1 FROM activity_revision r JOIN activity a ON a.id = r.activity_id
                    WHERE a.id = p.activity_id AND (r.status <> 'APPROVED' OR r.id = a.live_revision_id)
                      AND jsonb_exists(r.content -> 'photos', p.id::text))
             ORDER BY p.created_at LIMIT 100""")
    List<UUID> unused(Instant before);
}
