package tn.exploretunisia.catalog.provider.adapter.out.persistence;

import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import tn.exploretunisia.catalog.provider.domain.ProviderCopy;

import java.util.Optional;
import java.util.UUID;

public interface ProviderCopyRepository extends Repository<ProviderCopy, UUID> {

    Optional<ProviderCopy> findById(UUID providerId);

    /** Does nothing when a newer version is already here. */
    @Modifying
    @Query(nativeQuery = true, value = """
            INSERT INTO provider_copy (provider_id, business_name, status, stays_allowed, version)
            VALUES (:providerId, :businessName, :status, :staysAllowed, :version)
            ON CONFLICT (provider_id) DO UPDATE
               SET business_name = EXCLUDED.business_name, status = EXCLUDED.status,
                   stays_allowed = EXCLUDED.stays_allowed, version = EXCLUDED.version
             WHERE provider_copy.version <= EXCLUDED.version
            """)
    void saveUnlessOlder(UUID providerId, String businessName, String status, boolean staysAllowed, long version);
}
