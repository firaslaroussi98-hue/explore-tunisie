package tn.exploretunisia.catalog.category.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import tn.exploretunisia.catalog.validity.domain.Validity;

import java.util.UUID;

/** Activity category (e.g. boat-trips, hiking, cultural). Seeded and admin-managed. */
@Entity
@Table(name = "category")
public class Category {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "code", nullable = false, unique = true, length = 64)
    private String code;

    @Column(name = "name_en", nullable = false)
    private String nameEn;

    @Column(name = "name_fr", nullable = false)
    private String nameFr;

    @Column(name = "name_ar", nullable = false)
    private String nameAr;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    @Embedded
    private Validity validity;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    protected Category() {
        // for JPA
    }

    /** @param code is in the address of its page, so it never changes */
    public static Category create(String code) {
        Category category = new Category();
        category.id = UUID.randomUUID();
        category.code = code;
        return category;
    }

    public void change(String nameFr, String nameAr, String nameEn, int sortOrder, Validity validity) {
        this.nameFr = nameFr.strip();
        this.nameAr = nameAr.strip();
        this.nameEn = nameEn.strip();
        this.sortOrder = sortOrder;
        this.validity = validity;
    }

    public long getVersion() {
        return version;
    }

    public UUID getId() {
        return id;
    }

    public String getCode() {
        return code;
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

    public int getSortOrder() {
        return sortOrder;
    }

    public Validity getValidity() {
        return validity;
    }

    /** Without its end it counts again. */
    public void restore() {
        this.validity = validity.withoutEnd();
    }
}
