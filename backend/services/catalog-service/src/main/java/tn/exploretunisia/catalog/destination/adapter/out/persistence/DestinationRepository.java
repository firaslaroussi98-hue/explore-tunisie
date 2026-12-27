package tn.exploretunisia.catalog.destination.adapter.out.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import tn.exploretunisia.catalog.destination.domain.Destination;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DestinationRepository extends JpaRepository<Destination, UUID> {

    @Query("""
            select x from Destination x where x.validity.from <= :today and (x.validity.to is null or x.validity.to > :today)
             order by x.sortOrder, x.nameEn""")
    List<Destination> findCurrent(LocalDate today);

    /** With those that have not begun yet. */
    @Query("select x from Destination x where x.validity.to is null or x.validity.to > :today order by x.sortOrder, x.nameEn")
    List<Destination> findNotEnded(LocalDate today);

    @Query("select x from Destination x where x.validity.to <= :today order by x.validity.to desc, x.nameEn")
    List<Destination> findEnded(LocalDate today);

    boolean existsBySlug(String slug);

    Optional<Destination> findBySlug(String slug);
}
