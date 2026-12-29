package tn.exploretunisia.identity.partner.adapter.out.persistence;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import tn.exploretunisia.identity.partner.domain.PartnerProfile;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface PartnerProfileRepository extends JpaRepository<PartnerProfile, UUID> {

    Optional<PartnerProfile> findByUserProfileKeycloakUserId(UUID keycloakUserId);

    boolean existsByUserProfileKeycloakUserIdAndStatusNot(UUID keycloakUserId, PartnerProfile.Status status);

    Optional<PartnerProfile> findByCodeAndStatus(String code, PartnerProfile.Status status);

    Page<PartnerProfile> findByStatusOrderBySubmittedAtAscId(PartnerProfile.Status status, Pageable pageable);

    List<PartnerProfile> findTop50ByAccessPendingTrueOrderByUpdatedAt();

    /** Two decisions about the same partner wait for each other. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM PartnerProfile p WHERE p.id = :id")
    Optional<PartnerProfile> lock(UUID id);

    /** @return 0 when the partner changed since it was read */
    @Modifying
    @Transactional
    @Query("UPDATE PartnerProfile p SET p.accessPending = false WHERE p.id = :id AND p.version = :version")
    int accessUpdated(UUID id, long version);

    @Modifying
    @Transactional
    @Query("UPDATE PartnerProfile p SET p.accessPending = true WHERE p.id = :id")
    void accessOutdated(UUID id);
}
