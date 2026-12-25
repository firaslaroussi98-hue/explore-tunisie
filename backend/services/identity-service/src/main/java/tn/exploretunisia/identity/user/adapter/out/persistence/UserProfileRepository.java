package tn.exploretunisia.identity.user.adapter.out.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import tn.exploretunisia.identity.user.domain.UserProfile;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface UserProfileRepository extends JpaRepository<UserProfile, UUID> {

    Optional<UserProfile> findByKeycloakUserId(UUID keycloakUserId);

    Optional<UserProfile> findByEmail(String email);

    @Query("SELECT COUNT(u) > 0 FROM UserProfile u WHERE u.email = :email")
    boolean existsByEmail(String email);

    @Query("SELECT COUNT(u) > 0 FROM UserProfile u WHERE u.keycloakUserId = :keycloakUserId")
    boolean existsByKeycloakUserId(UUID keycloakUserId);
}