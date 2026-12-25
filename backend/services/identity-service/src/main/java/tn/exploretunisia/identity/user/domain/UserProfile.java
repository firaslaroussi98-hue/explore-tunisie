package tn.exploretunisia.identity.user.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "user_profile")
public class UserProfile {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "keycloak_user_id", nullable = false, unique = true, updatable = false)
    private UUID keycloakUserId;

    @Column(name = "email", nullable = false, unique = true)
    private String email;

    @Column(name = "first_name", length = 100)
    private String firstName;

    @Column(name = "last_name", length = 100)
    private String lastName;

    @Column(name = "language", nullable = false, length = 5)
    private String language;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    protected UserProfile() {
        // for JPA
    }

    public static UserProfile create(UUID keycloakUserId, String email, String firstName, String lastName,
                                     String language, Instant now) {
        Objects.requireNonNull(keycloakUserId, "keycloakUserId");
        Objects.requireNonNull(email, "email");

        UserProfile profile = new UserProfile();
        profile.id = UUID.randomUUID();
        profile.keycloakUserId = keycloakUserId;
        profile.email = email.toLowerCase();
        profile.firstName = firstName;
        profile.lastName = lastName;
        profile.language = (language == null || language.isBlank()) ? "EN" : language;
        profile.createdAt = now;
        profile.updatedAt = now;
        return profile;
    }

    public void updateProfile(String email, String firstName, String lastName, String language, Instant now) {
        if (email != null && !email.isBlank()) {
            this.email = email.toLowerCase();
        }
        if (firstName != null && !firstName.isBlank()) {
            this.firstName = firstName;
        }
        if (lastName != null && !lastName.isBlank()) {
            this.lastName = lastName;
        }
        if (language != null && !language.isBlank()) {
            this.language = language;
        }
        this.updatedAt = now;
    }

    public UUID getId() {
        return id;
    }

    public UUID getKeycloakUserId() {
        return keycloakUserId;
    }

    public String getEmail() {
        return email;
    }

    public String getFirstName() {
        return firstName;
    }

    public String getLastName() {
        return lastName;
    }

    public String getLanguage() {
        return language;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}