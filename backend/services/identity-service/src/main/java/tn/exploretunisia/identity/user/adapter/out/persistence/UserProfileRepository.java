package tn.exploretunisia.identity.user.adapter.out.persistence;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Limit;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import tn.exploretunisia.identity.user.domain.UserProfile;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface UserProfileRepository extends JpaRepository<UserProfile, UUID> {

    Optional<UserProfile> findByKeycloakUserId(UUID keycloakUserId);

    Optional<UserProfile> findByEmail(String email);

    /** Closing, restoring, erasing and applying as a provider wait for each other. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT u FROM UserProfile u WHERE u.keycloakUserId = :keycloakUserId")
    Optional<UserProfile> lock(UUID keycloakUserId);

    Page<UserProfile> findByValidToNotNullOrderByValidToDescId(Pageable pageable);

    Optional<UserProfile> findByEmailAndValidToNotNull(String email);

    @Query("SELECT u.keycloakUserId FROM UserProfile u WHERE u.validTo <= :before AND u.erasedAt IS NULL ORDER BY u.validTo")
    List<UUID> toErase(Instant before, Limit limit);

    @Query("SELECT COUNT(u) > 0 FROM UserProfile u WHERE u.email = :email")
    boolean existsByEmail(String email);

    @Query("SELECT COUNT(u) > 0 FROM UserProfile u WHERE u.keycloakUserId = :keycloakUserId")
    boolean existsByKeycloakUserId(UUID keycloakUserId);
}