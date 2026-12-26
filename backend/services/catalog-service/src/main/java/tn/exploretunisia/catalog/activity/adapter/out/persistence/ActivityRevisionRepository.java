package tn.exploretunisia.catalog.activity.adapter.out.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import tn.exploretunisia.catalog.activity.domain.ActivityRevision;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ActivityRevisionRepository extends JpaRepository<ActivityRevision, UUID> {

    @Query("""
            select r from ActivityRevision r where r.activityId = :activityId
               and r.status <> tn.exploretunisia.catalog.activity.domain.RevisionStatus.APPROVED""")
    Optional<ActivityRevision> findOpen(UUID activityId);

    @Query("""
            select r from ActivityRevision r where r.activityId in :activityIds
               and r.status <> tn.exploretunisia.catalog.activity.domain.RevisionStatus.APPROVED""")
    List<ActivityRevision> findOpen(Collection<UUID> activityIds);
}
