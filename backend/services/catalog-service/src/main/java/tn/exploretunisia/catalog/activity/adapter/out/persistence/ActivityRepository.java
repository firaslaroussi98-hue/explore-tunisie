package tn.exploretunisia.catalog.activity.adapter.out.persistence;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import tn.exploretunisia.catalog.activity.domain.Activity;

import java.util.Optional;
import java.util.UUID;

public interface ActivityRepository extends JpaRepository<Activity, UUID>, JpaSpecificationExecutor<Activity> {

    Optional<Activity> findBySlug(String slug);

    boolean existsBySlug(String slug);

    Page<Activity> findByProviderId(UUID providerId, Pageable pageable);
}
