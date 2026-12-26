package tn.exploretunisia.identity.provider.adapter.out.persistence;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import tn.exploretunisia.identity.provider.domain.ProviderDocument;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface ProviderDocumentRepository extends JpaRepository<ProviderDocument, UUID> {

    List<ProviderDocument> findByApplicationIdOrderByCreatedAt(UUID applicationId);

    List<ProviderDocument> findByApplicationIdAndStatusNotOrderByCreatedAt(UUID applicationId,
                                                                           ProviderDocument.Status status);

    @Query("SELECT d FROM ProviderDocument d WHERE d.createdAt < :before "
            + "AND (d.status <> READY OR d.uploadRemoved = false) ORDER BY d.createdAt")
    List<ProviderDocument> toCleanUp(Instant before, Limit limit);
}
