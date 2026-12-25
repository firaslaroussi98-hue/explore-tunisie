package tn.exploretunisia.identity.provider.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import tn.exploretunisia.identity.user.domain.UserProfile;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "provider_profile")
public class ProviderProfile {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @OneToOne
    @JoinColumn(name = "user_profile_id", nullable = false, unique = true, updatable = false)
    private UserProfile userProfile;

    @Column(name = "business_name", nullable = false, length = 255)
    private String businessName;

    @Column(name = "contact_email", nullable = false)
    private String contactEmail;

    @Column(name = "phone", length = 20)
    private String phone;

    @Column(name = "address", length = 500)
    private String address;

    @Column(name = "siren_number", length = 20)
    private String sirenNumber;

    @Column(name = "description", columnDefinition = "text")
    private String description;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    protected ProviderProfile() {
        // for JPA
    }

    public static ProviderProfile create(UserProfile userProfile, String businessName, String contactEmail,
                                          String phone, String address, String sirenNumber, Instant now) {
        Objects.requireNonNull(userProfile, "userProfile");
        Objects.requireNonNull(businessName, "businessName");
        Objects.requireNonNull(contactEmail, "contactEmail");

        ProviderProfile profile = new ProviderProfile();
        profile.id = UUID.randomUUID();
        profile.userProfile = userProfile;
        profile.businessName = businessName;
        profile.contactEmail = contactEmail.toLowerCase();
        profile.phone = phone;
        profile.address = address;
        profile.sirenNumber = sirenNumber;
        profile.createdAt = now;
        profile.updatedAt = now;
        return profile;
    }

    public void updateProfile(String businessName, String contactEmail, String phone,
                              String address, String description, Instant now) {
        if (businessName != null && !businessName.isBlank()) {
            this.businessName = businessName;
        }
        if (contactEmail != null && !contactEmail.isBlank()) {
            this.contactEmail = contactEmail.toLowerCase();
        }
        if (phone != null) {
            this.phone = phone;
        }
        if (address != null) {
            this.address = address;
        }
        if (description != null) {
            this.description = description;
        }
        this.updatedAt = now;
    }

    public UUID getId() {
        return id;
    }

    public UserProfile getUserProfile() {
        return userProfile;
    }

    public UUID getUserProfileId() {
        return userProfile.getId();
    }

    public UUID getKeycloakUserId() {
        return userProfile.getKeycloakUserId();
    }

    public String getBusinessName() {
        return businessName;
    }

    public String getContactEmail() {
        return contactEmail;
    }

    public String getPhone() {
        return phone;
    }

    public String getAddress() {
        return address;
    }

    public String getSirenNumber() {
        return sirenNumber;
    }

    public String getDescription() {
        return description;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}