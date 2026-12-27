package tn.exploretunisia.catalog.destination.adapter.out.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.exploretunisia.catalog.destination.domain.Destination;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DestinationRepository extends JpaRepository<Destination, UUID> {

    List<Destination> findByActiveTrueOrderBySortOrderAscNameEnAsc();

    List<Destination> findAllByOrderBySortOrderAscNameEnAsc();

    boolean existsBySlug(String slug);

    Optional<Destination> findBySlug(String slug);
}
