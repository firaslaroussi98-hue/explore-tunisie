package tn.exploretunisia.catalog.region.adapter.out.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import tn.exploretunisia.catalog.region.domain.Region;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public interface RegionRepository extends JpaRepository<Region, UUID> {

    @Query("""
            select x from Region x where x.validity.from <= :today and (x.validity.to is null or x.validity.to > :today)
             order by x.sortOrder, x.nameEn""")
    List<Region> findCurrent(LocalDate today);

    /** Those in which travelers find a public activity. */
    @Query(value = """
            SELECT DISTINCT d.region_id FROM destination d JOIN activity a ON a.destination_id = d.id
             WHERE d.region_id IS NOT NULL AND a.status = 'PUBLISHED'
               AND NOT EXISTS (SELECT 1 FROM provider_copy p WHERE p.provider_id = a.provider_id AND p.status <> 'ACTIVE')
               AND (a.nights = 0 AND a.duration_minutes < 1440 OR EXISTS (SELECT 1 FROM provider_copy p WHERE p.provider_id = a.provider_id AND p.stays_allowed))""",
            nativeQuery = true)
    Set<UUID> findWithActivities();

    /** With those that have not begun yet. */
    @Query("select x from Region x where x.validity.to is null or x.validity.to > :today order by x.sortOrder, x.nameEn")
    List<Region> findNotEnded(LocalDate today);

    @Query("select x from Region x where x.validity.to <= :today order by x.validity.to desc, x.nameEn")
    List<Region> findEnded(LocalDate today);

    boolean existsBySlug(String slug);

    Optional<Region> findBySlug(String slug);
}
