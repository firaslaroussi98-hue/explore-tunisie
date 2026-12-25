package tn.exploretunisia.identity.provider.adapter.out.persistence;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import tn.exploretunisia.identity.provider.domain.ProviderApplication;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ProviderApplicationRepository extends JpaRepository<ProviderApplication, UUID> {

    Optional<ProviderApplication> findFirstByProviderIdOrderByCreatedAtDesc(UUID providerId);

    /** Serialises the applicant's changes with the submission and the decision. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT a FROM ProviderApplication a WHERE a.id = :id")
    Optional<ProviderApplication> lock(UUID id);

    Page<ProviderApplication> findByStatusOrderBySubmittedAtAsc(ProviderApplication.Status status, Pageable pageable);

    @Query("SELECT d.applicationId FROM ProviderDocument d, ProviderApplication a WHERE a.id = d.applicationId "
            + "AND a.status = REJECTED AND a.decidedAt < :before GROUP BY d.applicationId")
    List<UUID> rejectedWithDocumentsBefore(Instant before);
}
