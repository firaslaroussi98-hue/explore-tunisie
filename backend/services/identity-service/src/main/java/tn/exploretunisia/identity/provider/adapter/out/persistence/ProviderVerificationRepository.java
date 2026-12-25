package tn.exploretunisia.identity.provider.adapter.out.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import tn.exploretunisia.identity.provider.domain.ProviderVerification;
import tn.exploretunisia.identity.provider.domain.ProviderVerification.VerificationStatus;

import java.util.List;
import java.util.UUID;

@Repository
public interface ProviderVerificationRepository extends JpaRepository<ProviderVerification, UUID> {

    boolean existsByProviderProfileIdAndStatus(UUID providerProfileId, VerificationStatus status);

    List<ProviderVerification> findByStatusOrderBySubmittedAtAsc(VerificationStatus status);

    List<ProviderVerification> findByProviderProfileIdOrderBySubmittedAtDesc(UUID providerProfileId);
}
