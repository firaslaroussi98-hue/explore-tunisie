package tn.exploretunisia.identity.provider.adapter.out.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import tn.exploretunisia.identity.provider.domain.ProviderProfile;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface ProviderProfileRepository extends JpaRepository<ProviderProfile, UUID> {

    Optional<ProviderProfile> findByUserProfileId(UUID userProfileId);

    boolean existsByUserProfileId(UUID userProfileId);

    Optional<ProviderProfile> findByUserProfileKeycloakUserId(UUID keycloakUserId);
}
