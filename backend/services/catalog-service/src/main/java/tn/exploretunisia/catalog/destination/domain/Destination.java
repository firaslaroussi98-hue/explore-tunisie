package tn.exploretunisia.catalog.destination.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * A place experiences happen in. The platform starts focused on El Haouaria but the
 * model is not restricted to it, so expansion to other Tunisian destinations is a data
 * change rather than a schema change.
 */
@Entity
@Table(name = "destination")
public class Destination {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "slug", nullable = false, unique = true, length = 96)
    private String slug;

    @Column(name = "name_en", nullable = false)
    private String nameEn;

    @Column(name = "name_fr", nullable = false)
    private String nameFr;

    @Column(name = "name_ar", nullable = false)
    private String nameAr;

    @Column(name = "summary_en", nullable = false)
    private String summaryEn;

    @Column(name = "summary_fr", nullable = false)
    private String summaryFr;

    @Column(name = "summary_ar", nullable = false)
    private String summaryAr;

    @Column(name = "country_code", nullable = false, length = 2)
    private String countryCode;

    @Column(name = "region")
    private String region;

    @Column(name = "latitude", precision = 9, scale = 6)
    private BigDecimal latitude;

    @Column(name = "longitude", precision = 9, scale = 6)
    private BigDecimal longitude;

    @Column(name = "active", nullable = false)
    private boolean active;

    protected Destination() {
        // for JPA
    }

    public UUID getId() {
        return id;
    }

    public String getSlug() {
        return slug;
    }

    public String getNameEn() {
        return nameEn;
    }

    public String getNameFr() {
        return nameFr;
    }

    public String getNameAr() {
        return nameAr;
    }

    public String getSummaryEn() {
        return summaryEn;
    }

    public String getSummaryFr() {
        return summaryFr;
    }

    public String getSummaryAr() {
        return summaryAr;
    }

    public String getCountryCode() {
        return countryCode;
    }

    public String getRegion() {
        return region;
    }

    public BigDecimal getLatitude() {
        return latitude;
    }

    public BigDecimal getLongitude() {
        return longitude;
    }

    public boolean isActive() {
        return active;
    }
}
