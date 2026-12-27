package tn.exploretunisia.identity.provider.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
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

    public enum Status { APPLICANT, ACTIVE, SUSPENDED }

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @OneToOne
    @JoinColumn(name = "user_profile_id", nullable = false, unique = true, updatable = false)
    private UserProfile userProfile;

    @Column(name = "business_name", nullable = false, length = 255)
    private String businessName;

    /** Empty once the person is erased. */
    @Column(name = "contact_email")
    private String contactEmail;

    @Column(name = "phone", length = 20)
    private String phone;

    @Column(name = "address", length = 500)
    private String address;

    @Column(name = "registration_number", length = 40)
    private String registrationNumber;

    @Column(name = "description", columnDefinition = "text")
    private String description;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private Status status = Status.APPLICANT;

    @Column(name = "approved_at")
    private Instant approvedAt;

    @Column(name = "access_pending", nullable = false)
    private boolean accessPending;

    protected ProviderProfile() {
        // for JPA
    }

    public static ProviderProfile create(UserProfile userProfile, String businessName, String contactEmail,
                                          String phone, String address, String registrationNumber, Instant now) {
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
        profile.registrationNumber = registrationNumber;
        profile.createdAt = now;
        profile.updatedAt = now;
        return profile;
    }

    /** The next three change what the person may do. Keycloak follows a moment later: see accessPending. */
    public void activate(Instant now) {
        moveTo(Status.ACTIVE, Status.APPLICANT, now);
        approvedAt = now;
    }

    public void suspend(Instant now) {
        moveTo(Status.SUSPENDED, Status.ACTIVE, now);
    }

    public void reactivate(Instant now) {
        moveTo(Status.ACTIVE, Status.SUSPENDED, now);
    }

    private void moveTo(Status target, Status expected, Instant now) {
        if (status != expected) {
            throw new ProviderDomainException("PROVIDER_STATE_CONFLICT",
                    "A provider in status " + status + " cannot become " + target);
        }
        status = target;
        accessPending = true;
        updatedAt = now;
    }

    public boolean isOwnedBy(UUID keycloakUserId) {
        return userProfile.getKeycloakUserId().equals(keycloakUserId);
    }

    public boolean isActive() {
        return status == Status.ACTIVE;
    }

    public Status getStatus() {
        return status;
    }

    public long getVersion() {
        return version;
    }

    public boolean isAccessPending() {
        return accessPending;
    }

    /** An application may still correct everything; an active provider keeps its registration number. */
    public void complete(String businessName, String contactEmail, String phone, String address,
                         String registrationNumber, String description, Instant now) {
        updateProfile(businessName, contactEmail, phone, address, description, now);
        this.registrationNumber = registrationNumber;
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

    /** Of an applicant whose account was closed: only the number stays. A provider needs a decision by people. */
    public void erase(Instant now) {
        if (status != Status.APPLICANT) {
            throw new IllegalStateException("Provider " + id + " is " + status + " and cannot be erased");
        }
        businessName = "-";
        contactEmail = null;
        phone = null;
        address = null;
        registrationNumber = null;
        description = null;
        updatedAt = now;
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

    public String getRegistrationNumber() {
        return registrationNumber;
    }

    public String getDescription() {
        return description;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    /** Null for an applicant. */
    public Instant getApprovedAt() {
        return approvedAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}