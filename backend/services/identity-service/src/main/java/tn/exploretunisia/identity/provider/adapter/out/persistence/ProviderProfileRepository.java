package tn.exploretunisia.identity.provider.adapter.out.persistence;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import tn.exploretunisia.identity.provider.domain.ProviderProfile;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface ProviderProfileRepository extends JpaRepository<ProviderProfile, UUID> {

    Optional<ProviderProfile> findByUserProfileId(UUID userProfileId);

    boolean existsByUserProfileId(UUID userProfileId);

    Optional<ProviderProfile> findByUserProfileKeycloakUserId(UUID keycloakUserId);

    List<ProviderProfile> findTop50ByAccessPendingTrueOrderByUpdatedAt();

    Page<ProviderProfile> findByProposedNameNotNullOrderByNameProposedAt(Pageable pageable);

    /** @return 0 when the provider changed since it was read */
    @Modifying
    @Transactional
    @Query("UPDATE ProviderProfile p SET p.accessPending = false WHERE p.id = :id AND p.version = :version")
    int accessUpdated(UUID id, long version);

    @Modifying
    @Transactional
    @Query("UPDATE ProviderProfile p SET p.accessPending = true WHERE p.id = :id")
    void accessOutdated(UUID id);
}
