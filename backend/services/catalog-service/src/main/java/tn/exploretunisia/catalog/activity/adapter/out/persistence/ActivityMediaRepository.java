package tn.exploretunisia.catalog.activity.adapter.out.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.exploretunisia.catalog.activity.domain.ActivityMedia;

import java.util.List;
import java.util.UUID;

public interface ActivityMediaRepository extends JpaRepository<ActivityMedia, UUID> {

    List<ActivityMedia> findByActivityIdOrderBySortOrderAsc(UUID activityId);
}
