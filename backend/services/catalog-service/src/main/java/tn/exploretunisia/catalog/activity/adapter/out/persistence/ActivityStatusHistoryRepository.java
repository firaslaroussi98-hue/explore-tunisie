package tn.exploretunisia.catalog.activity.adapter.out.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.exploretunisia.catalog.activity.domain.ActivityStatusHistory;

import java.util.List;
import java.util.UUID;

public interface ActivityStatusHistoryRepository extends JpaRepository<ActivityStatusHistory, UUID> {

    List<ActivityStatusHistory> findByActivityIdOrderByChangedAtAsc(UUID activityId);
}
