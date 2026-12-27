package tn.exploretunisia.catalog.provider.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.util.UUID;

/** What identity-service last said about a provider. Only events change it. */
@Entity
@Table(name = "provider_copy")
public class ProviderCopy {

    private static final String ACTIVE = "ACTIVE";

    @Id
    @Column(name = "provider_id")
    private UUID providerId;
    @Column(name = "business_name", nullable = false)
    private String businessName;
    @Column(nullable = false)
    private String status;
    /** The version of the provider in identity-service, not of this row. */
    @Column(name = "version", nullable = false)
    private long sourceVersion;

    protected ProviderCopy() {
        // for JPA
    }

    /** Suspended, or the account is closed: nothing of this provider is shown. */
    public boolean isAway() {
        return !ACTIVE.equals(status);
    }

    public String getBusinessName() {
        return businessName;
    }
}
