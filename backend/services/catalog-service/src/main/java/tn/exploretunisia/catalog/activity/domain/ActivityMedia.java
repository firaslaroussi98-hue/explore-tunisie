package tn.exploretunisia.catalog.activity.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Metadata reference to an object stored in MinIO. The binary itself lives in object
 * storage; only the descriptor is persisted in catalog_db.
 */
@Entity
@Table(name = "activity_media")
public class ActivityMedia {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "activity_id", nullable = false, updatable = false)
    private UUID activityId;

    @Column(name = "object_key", nullable = false, unique = true)
    private String objectKey;

    @Enumerated(EnumType.STRING)
    @Column(name = "media_type", nullable = false, length = 16)
    private MediaType mediaType;

    @Column(name = "mime_type", nullable = false, length = 128)
    private String mimeType;

    @Column(name = "size_bytes")
    private Long sizeBytes;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    @Enumerated(EnumType.STRING)
    @Column(name = "visibility", nullable = false, length = 16)
    private MediaVisibility visibility;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected ActivityMedia() {
        // for JPA
    }

    public static ActivityMedia register(UUID activityId, String objectKey, MediaType mediaType,
                                         String mimeType, Long sizeBytes, int sortOrder,
                                         MediaVisibility visibility, Instant now) {
        ActivityMedia media = new ActivityMedia();
        media.id = UUID.randomUUID();
        media.activityId = Objects.requireNonNull(activityId);
        if (objectKey == null || objectKey.isBlank()) {
            throw ActivityDomainException.invalid("objectKey is required");
        }
        media.objectKey = objectKey;
        media.mediaType = Objects.requireNonNull(mediaType);
        media.mimeType = Objects.requireNonNull(mimeType);
        media.sizeBytes = sizeBytes;
        media.sortOrder = sortOrder;
        media.visibility = visibility == null ? MediaVisibility.PUBLIC : visibility;
        media.createdAt = now;
        return media;
    }

    public UUID getId() {
        return id;
    }

    public UUID getActivityId() {
        return activityId;
    }

    public String getObjectKey() {
        return objectKey;
    }

    public MediaType getMediaType() {
        return mediaType;
    }

    public String getMimeType() {
        return mimeType;
    }

    public Long getSizeBytes() {
        return sizeBytes;
    }

    public int getSortOrder() {
        return sortOrder;
    }

    public MediaVisibility getVisibility() {
        return visibility;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
