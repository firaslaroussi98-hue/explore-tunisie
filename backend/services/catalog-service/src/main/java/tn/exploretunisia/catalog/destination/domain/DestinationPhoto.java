package tn.exploretunisia.catalog.destination.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import tn.exploretunisia.catalog.photo.domain.StoredPhoto;

import java.time.Instant;
import java.util.UUID;

/** A photo of a destination. The first one is the cover. */
@Entity
@Table(name = "destination_photo")
public class DestinationPhoto extends StoredPhoto {

    @Column(name = "destination_id", nullable = false, updatable = false)
    private UUID destinationId;

    @Embedded
    private PhotoCredit credit;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    @Column(name = "valid_to")
    private Instant validTo;

    protected DestinationPhoto() {
        // for JPA
    }

    public DestinationPhoto(UUID destinationId, String contentType, long sizeBytes, PhotoCredit credit, int sortOrder, Instant now) {
        super(contentType, sizeBytes, now);
        this.destinationId = destinationId;
        this.credit = credit;
        this.sortOrder = sortOrder;
    }

    public void describe(PhotoCredit newCredit, int newOrder) {
        this.credit = newCredit;
        this.sortOrder = newOrder;
    }

    /** It leaves the site; the file and the row stay. */
    public void end(Instant now) {
        this.validTo = now;
    }

    public boolean hasEnded() {
        return validTo != null;
    }

    public UUID getDestinationId() {
        return destinationId;
    }

    public PhotoCredit getCredit() {
        return credit;
    }

    public int getSortOrder() {
        return sortOrder;
    }
}
