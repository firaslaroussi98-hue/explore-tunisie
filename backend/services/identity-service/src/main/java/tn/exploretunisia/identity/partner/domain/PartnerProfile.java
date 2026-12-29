package tn.exploretunisia.identity.partner.domain;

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
import java.util.EnumSet;
import java.util.UUID;

/** A hotel that sends travelers to the site, from its request until it leaves. */
@Entity
@Table(name = "partner_profile")
public class PartnerProfile {

    public enum Status {
        SUBMITTED, REFUSED, ACTIVE, SUSPENDED,
        /** The person closed the account. */
        CLOSED
    }

    /** Everything the partner writes. */
    public record Details(String name, String contactEmail, String phone, String address, String registrationNumber) {
    }

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @OneToOne
    @JoinColumn(name = "user_profile_id", nullable = false, unique = true, updatable = false)
    private UserProfile userProfile;

    @Column(name = "name", nullable = false)
    private String name;

    /** This and the next three are empty once the person is erased. */
    @Column(name = "contact_email")
    private String contactEmail;

    @Column(name = "phone", length = 20)
    private String phone;

    @Column(name = "address", length = 500)
    private String address;

    @Column(name = "registration_number", length = 40)
    private String registrationNumber;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private Status status;

    @Column(name = "code", length = 8)
    private String code;

    @Column(name = "reason", length = 2000)
    private String reason;

    @Column(name = "submitted_at", nullable = false)
    private Instant submittedAt;

    @Column(name = "decided_at")
    private Instant decidedAt;

    @Column(name = "access_pending", nullable = false)
    private boolean accessPending;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    protected PartnerProfile() {
        // for JPA
    }

    public static PartnerProfile submitted(UserProfile userProfile, Details details, Instant now) {
        PartnerProfile partner = new PartnerProfile();
        partner.id = UUID.randomUUID();
        partner.userProfile = userProfile;
        partner.createdAt = now;
        partner.status = Status.SUBMITTED;
        partner.write(details, now);
        return partner;
    }

    /** Corrects a request that waits, or asks again after a refusal. */
    public void submit(Details details, Instant now) {
        require(Status.SUBMITTED, Status.SUBMITTED, Status.REFUSED);
        status = Status.SUBMITTED;
        reason = null;
        write(details, now);
    }

    private void write(Details details, Instant now) {
        name = details.name();
        registrationNumber = details.registrationNumber();
        contact(details.contactEmail(), details.phone(), details.address());
        submittedAt = now;
        updatedAt = now;
    }

    private void contact(String contactEmail, String phone, String address) {
        this.contactEmail = contactEmail.toLowerCase();
        this.phone = phone;
        this.address = address;
    }

    /** The name and the number stay as the team checked them. */
    public void changeContact(String contactEmail, String phone, String address, Instant now) {
        require(Status.ACTIVE, Status.ACTIVE);
        contact(contactEmail, phone, address);
        updatedAt = now;
    }

    public void accept(String newCode, Instant now) {
        require(Status.ACTIVE, Status.SUBMITTED);
        code = newCode;
        decidedAt = now;
        become(Status.ACTIVE, null, now);
    }

    /** The person never had the role, so the login server has nothing to learn. */
    public void refuse(String why, Instant now) {
        require(Status.REFUSED, Status.SUBMITTED);
        status = Status.REFUSED;
        reason = why;
        decidedAt = now;
        updatedAt = now;
    }

    public void suspend(String why, Instant now) {
        require(Status.SUSPENDED, Status.ACTIVE);
        become(Status.SUSPENDED, why, now);
    }

    public void reactivate(Instant now) {
        require(Status.ACTIVE, Status.SUSPENDED);
        become(Status.ACTIVE, null, now);
    }

    public void close(Instant now) {
        require(Status.CLOSED, Status.ACTIVE);
        become(Status.CLOSED, null, now);
    }

    public void reopen(Instant now) {
        require(Status.ACTIVE, Status.CLOSED);
        become(Status.ACTIVE, null, now);
    }

    private void become(Status target, String why, Instant now) {
        status = target;
        reason = why;
        accessPending = true;
        updatedAt = now;
    }

    private void require(Status target, Status first, Status... others) {
        if (!EnumSet.of(first, others).contains(status)) {
            throw new PartnerDomainException("PARTNER_STATE_CONFLICT", "A partner in status " + status + " cannot become or stay " + target);
        }
    }

    /** Of an account that was closed: only the number and the code stay. */
    public void erase(Instant now) {
        if (status != Status.REFUSED && status != Status.CLOSED) {
            throw new IllegalStateException("Partner " + id + " is " + status + " and cannot be erased");
        }
        name = "-";
        contactEmail = null;
        phone = null;
        address = null;
        registrationNumber = null;
        reason = null;
        updatedAt = now;
    }

    public boolean isOwnedBy(UUID keycloakUserId) {
        return getKeycloakUserId().equals(keycloakUserId);
    }

    public boolean isActive() {
        return status == Status.ACTIVE;
    }

    public UUID getId() {
        return id;
    }

    public UUID getKeycloakUserId() {
        return userProfile.getKeycloakUserId();
    }

    public String getName() {
        return name;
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

    public Status getStatus() {
        return status;
    }

    /** Null until it is accepted. */
    public String getCode() {
        return code;
    }

    public String getReason() {
        return reason;
    }

    public Instant getSubmittedAt() {
        return submittedAt;
    }

    public Instant getDecidedAt() {
        return decidedAt;
    }

    public long getVersion() {
        return version;
    }
}
