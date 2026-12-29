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

    public enum Status {
        APPLICANT, ACTIVE, SUSPENDED,
        /** The person closed the account. */
        CLOSED
    }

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

    /** Waits for staff. Travelers still read the old name. */
    @Column(name = "proposed_name", length = 255)
    private String proposedName;

    @Column(name = "name_proposed_at")
    private Instant nameProposedAt;

    @Column(name = "name_refusal_reason", length = 2000)
    private String nameRefusalReason;

    @Column(name = "access_pending", nullable = false)
    private boolean accessPending;

    /** Staff have checked the licence for trips with nights. */
    @Column(name = "stays_allowed", nullable = false)
    private boolean staysAllowed;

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

    /** The next five change what the person may do. Keycloak follows a moment later: see accessPending. */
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

    /** What waited for a decision needs none any more. */
    public void close(Instant now) {
        moveTo(Status.CLOSED, Status.ACTIVE, now);
        proposedName = null;
        nameProposedAt = null;
        nameRefusalReason = null;
    }

    public void reopen(Instant now) {
        moveTo(Status.ACTIVE, Status.CLOSED, now);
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

    public void allowStays(Instant now) {
        if (!isActive()) {
            throw new ProviderDomainException("PROVIDER_STATE_CONFLICT", "Only an active provider gets this permission");
        }
        staysAllowed = true;
        updatedAt = now;
    }

    public void forbidStays(Instant now) {
        staysAllowed = false;
        updatedAt = now;
    }

    public boolean isStaysAllowed() {
        return staysAllowed;
    }

    public boolean isAccessPending() {
        return accessPending;
    }

    /** An application may still correct everything; an active provider keeps its registration number. */
    public void complete(String businessName, String contactEmail, String phone, String address,
                         String registrationNumber, String description, Instant now) {
        updateProfile(contactEmail, phone, address, description, now);
        if (businessName != null && !businessName.isBlank()) {
            this.businessName = businessName;
        }
        this.registrationNumber = registrationNumber;
    }

    /** The name of today takes a proposal back. */
    public void proposeName(String name, Instant now) {
        if (name.equals(proposedName)) {
            return;
        }
        boolean another = !name.equals(businessName);
        proposedName = another ? name : null;
        nameProposedAt = another ? now : null;
        nameRefusalReason = null;
        updatedAt = now;
    }

    /** @param read the name that the staff member saw: the provider may have proposed another one since */
    public void acceptName(String read, Instant now) {
        requireProposed(read);
        businessName = proposedName;
        nameDecided(null, now);
    }

    public void refuseName(String read, String reason, Instant now) {
        requireProposed(read);
        nameDecided(reason, now);
    }

    private void requireProposed(String read) {
        if (proposedName == null || !proposedName.equals(read)) {
            throw new ProviderDomainException("NAME_CHANGED", "This name does not wait for a decision any more");
        }
    }

    private void nameDecided(String refusal, Instant now) {
        proposedName = null;
        nameProposedAt = null;
        nameRefusalReason = refusal;
        updatedAt = now;
    }

    /** Nothing changed, but an event follows: it needs a version of its own. */
    public void touch(Instant now) {
        updatedAt = now;
    }

    public void updateProfile(String contactEmail, String phone, String address, String description, Instant now) {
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

    /** Of an account that was closed: only the number stays. A provider who still works or is suspended needs a decision by people. */
    public void erase(Instant now) {
        if (status != Status.APPLICANT && status != Status.CLOSED) {
            throw new IllegalStateException("Provider " + id + " is " + status + " and cannot be erased");
        }
        businessName = "-";
        contactEmail = null;
        phone = null;
        address = null;
        registrationNumber = null;
        description = null;
        proposedName = null;
        nameProposedAt = null;
        nameRefusalReason = null;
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

    public String getProposedName() {
        return proposedName;
    }

    public Instant getNameProposedAt() {
        return nameProposedAt;
    }

    public String getNameRefusalReason() {
        return nameRefusalReason;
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