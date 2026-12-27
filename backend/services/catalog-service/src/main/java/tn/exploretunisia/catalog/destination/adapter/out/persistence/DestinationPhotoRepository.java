package tn.exploretunisia.catalog.destination.adapter.out.persistence;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import tn.exploretunisia.catalog.destination.domain.DestinationPhoto;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface DestinationPhotoRepository extends JpaRepository<DestinationPhoto, UUID> {

    @Query("""
            select p from DestinationPhoto p where p.destinationId in :destinations and p.validTo is null
               and p.status = tn.exploretunisia.catalog.photo.domain.StoredPhoto.Status.READY
             order by p.sortOrder, p.createdAt, p.id""")
    List<DestinationPhoto> findShown(Collection<UUID> destinations);

    /** With uploads that are not finished. */
    long countByDestinationIdAndValidToIsNull(UUID destinationId);

    @Query("""
            select p from DestinationPhoto p where p.createdAt < :before and (p.uploadRemoved = false
                or p.status <> tn.exploretunisia.catalog.photo.domain.StoredPhoto.Status.READY)
             order by p.createdAt""")
    List<DestinationPhoto> unfinished(Instant before, Limit limit);
}
