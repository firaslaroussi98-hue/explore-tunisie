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

    /** Empty once it is erased. */
    @Column(name = "email", unique = true)
    private String email;

    @Column(name = "first_name", length = 100)
    private String firstName;

    @Column(name = "last_name", length = 100)
    private String lastName;

    /** Of the emails. Empty until the person chooses one. */
    @Column(name = "language", length = 5)
    private String language;

    @Column(name = "valid_from", nullable = false, updatable = false)
    private Instant validFrom;

    /** When the account was closed. Empty: it is open. */
    @Column(name = "valid_to")
    private Instant validTo;

    @Column(name = "erasure_started_at")
    private Instant erasureStartedAt;

    @Column(name = "erased_at")
    private Instant erasedAt;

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
        profile.language = language == null || language.isBlank() ? null : language;
        profile.validFrom = now;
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

    public void close(Instant now) {
        if (validTo != null) {
            throw UserDomainException.closed();
        }
        this.validTo = now;
        this.updatedAt = now;
    }

    /** As it was, unless its erasure has begun. */
    public void restore(Instant now) {
        if (validTo == null) {
            throw UserDomainException.notClosed();
        }
        if (erasureStartedAt != null) {
            throw UserDomainException.erased();
        }
        this.validTo = null;
        this.updatedAt = now;
    }

    public void startErasure(Instant now) {
        if (validTo == null) {
            throw UserDomainException.notClosed();
        }
        if (erasureStartedAt == null) {
            this.erasureStartedAt = now;
            this.updatedAt = now;
        }
    }

    /** Only the number stays. */
    public void erase(Instant now) {
        if (erasureStartedAt == null) {
            throw new IllegalStateException("The erasure of " + id + " has not begun");
        }
        this.email = null;
        this.firstName = null;
        this.lastName = null;
        this.erasedAt = now;
        this.updatedAt = now;
    }

    public boolean isClosed() {
        return validTo != null;
    }

    public Instant getValidFrom() {
        return validFrom;
    }

    public Instant getValidTo() {
        return validTo;
    }

    public Instant getErasedAt() {
        return erasedAt;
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

    public long getVersion() {
        return version;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}