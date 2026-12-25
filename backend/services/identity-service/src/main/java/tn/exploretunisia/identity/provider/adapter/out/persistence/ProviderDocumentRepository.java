package tn.exploretunisia.identity.provider.adapter.out.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.exploretunisia.identity.provider.domain.ProviderDocument;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface ProviderDocumentRepository extends JpaRepository<ProviderDocument, UUID> {

    List<ProviderDocument> findByApplicationIdOrderByCreatedAt(UUID applicationId);

    List<ProviderDocument> findByApplicationIdAndStatusNotOrderByCreatedAt(UUID applicationId,
                                                                           ProviderDocument.Status status);

    List<ProviderDocument> findTop100ByStatusNotAndCreatedAtBefore(ProviderDocument.Status status, Instant before);
}
