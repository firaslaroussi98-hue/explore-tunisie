package tn.exploretunisia.identity.provider.adapter.out.persistence;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Limit;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import tn.exploretunisia.identity.provider.domain.ProviderApplication;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ProviderApplicationRepository extends JpaRepository<ProviderApplication, UUID> {

    Optional<ProviderApplication> findFirstByProviderIdAndPurposeOrderByCreatedAtDesc(UUID providerId,
            ProviderApplication.Purpose purpose);

    /** Serialises the applicant's changes with the submission and the decision. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT a FROM ProviderApplication a WHERE a.id = :id")
    Optional<ProviderApplication> lock(UUID id);

    Page<ProviderApplication> findByStatusOrderBySubmittedAtAsc(ProviderApplication.Status status, Pageable pageable);

    @Query("SELECT d.applicationId FROM ProviderDocument d, ProviderApplication a WHERE a.id = d.applicationId "
            + "AND a.status = REJECTED AND a.decidedAt < :before GROUP BY d.applicationId")
    List<UUID> rejectedWithDocumentsBefore(Instant before);

    /** A new document is a change too. After a change, the next silence begins again. */
    @Query("SELECT a.id FROM ProviderDocument d, ProviderApplication a WHERE a.id = d.applicationId AND a.status = DRAFT "
            + "AND d.status <> DELETING AND a.updatedAt < :before GROUP BY a.id, a.updatedAt, a.remindedAt "
            + "HAVING max(d.createdAt) < :before AND (a.remindedAt IS NULL OR a.remindedAt < a.updatedAt OR a.remindedAt < max(d.createdAt))")
    List<UUID> draftsToRemind(Instant before, Limit limit);

    @Query("SELECT a.id FROM ProviderDocument d, ProviderApplication a WHERE a.id = d.applicationId AND a.status = DRAFT "
            + "AND d.status <> DELETING AND a.updatedAt < :before AND a.remindedAt < :remindedBefore AND a.remindedAt > a.updatedAt "
            + "GROUP BY a.id, a.remindedAt HAVING max(d.createdAt) < :before AND max(d.createdAt) < a.remindedAt")
    List<UUID> draftsToEmpty(Instant before, Instant remindedBefore, Limit limit);

    @Query("SELECT a.id FROM ProviderApplication a, ProviderProfile p WHERE p.id = a.providerId AND p.userProfile.keycloakUserId = :user")
    List<UUID> idsOf(UUID user);

    /** Staff may have named the person in them. */
    @Modifying(clearAutomatically = false, flushAutomatically = true)
    @Query("UPDATE ProviderApplication a SET a.decisionReason = '-' WHERE a.providerId = :provider AND a.decisionReason IS NOT NULL")
    void eraseReasons(UUID provider);
}
