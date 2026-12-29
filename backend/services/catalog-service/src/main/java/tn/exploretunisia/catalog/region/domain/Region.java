package tn.exploretunisia.catalog.region.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import tn.exploretunisia.catalog.validity.domain.Validity;

import java.util.UUID;

/** A part of the country with several destinations, such as Cap Bon. Travelers see it once something can be done there. */
@Entity
@Table(name = "region")
public class Region {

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

    @Embedded
    private Validity validity;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    protected Region() {
        // for JPA
    }

    /** @param slug is in the address of its page, so it never changes */
    public static Region create(String slug) {
        Region region = new Region();
        region.id = UUID.randomUUID();
        region.slug = slug;
        return region;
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

    public Validity getValidity() {
        return validity;
    }

    /** Without its end it counts again. */
    public void restore() {
        this.validity = validity.withoutEnd();
    }
}
