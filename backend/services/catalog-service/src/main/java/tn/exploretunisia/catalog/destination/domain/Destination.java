package tn.exploretunisia.catalog.destination.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import tn.exploretunisia.catalog.validity.domain.Validity;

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

    @Column(name = "governorate")
    private String governorate;

    /** Empty only for a destination from before the regions. */
    @Column(name = "region_id")
    private UUID regionId;

    @Column(name = "latitude", precision = 9, scale = 6)
    private BigDecimal latitude;

    @Column(name = "longitude", precision = 9, scale = 6)
    private BigDecimal longitude;

    @Embedded
    private Validity validity;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    protected Destination() {
        // for JPA
    }

    /** @param slug is in the address of its page and names its photos, so it never changes */
    public static Destination create(String slug) {
        Destination destination = new Destination();
        destination.id = UUID.randomUUID();
        destination.slug = slug;
        destination.countryCode = "TN";
        return destination;
    }

    public void rename(String nameFr, String nameAr, String nameEn) {
        this.nameFr = nameFr.strip();
        this.nameAr = nameAr.strip();
        this.nameEn = nameEn.strip();
    }

    public void describe(String summaryFr, String summaryAr, String summaryEn) {
        this.summaryFr = summaryFr.strip();
        this.summaryAr = summaryAr.strip();
        this.summaryEn = summaryEn.strip();
    }

    public void locate(UUID regionId, String governorate, BigDecimal latitude, BigDecimal longitude) {
        this.regionId = regionId;
        this.governorate = governorate == null || governorate.isBlank() ? null : governorate.strip();
        this.latitude = latitude;
        this.longitude = longitude;
    }

    public void show(int sortOrder, Validity validity) {
        this.sortOrder = sortOrder;
        this.validity = validity;
    }

    public int getSortOrder() {
        return sortOrder;
    }

    public long getVersion() {
        return version;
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

    public String getGovernorate() {
        return governorate;
    }

    public UUID getRegionId() {
        return regionId;
    }

    public BigDecimal getLatitude() {
        return latitude;
    }

    public BigDecimal getLongitude() {
        return longitude;
    }

    public Validity getValidity() {
        return validity;
    }

    /** Without its end it counts again. */
    public void restore() {
        this.validity = validity.withoutEnd();
    }
}
