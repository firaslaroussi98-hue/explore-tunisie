package tn.exploretunisia.catalog.activity.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

/**
 * A photo in the private storage. The original may say where it was taken, so nobody receives it: pages only
 * show copies without that. Which version uses the photo is written in the version.
 */
@Entity
@Table(name = "activity_photo")
public class ActivityPhoto {

    public static final long MAX_SIZE_BYTES = 15L * 1024 * 1024;
    public static final Set<String> CONTENT_TYPES = Set.of("image/jpeg", "image/png", "image/webp");

    public enum Status { AWAITING_UPLOAD, CHECKING, READY, DELETING }

    @Id
    private UUID id;

    @Column(name = "activity_id", nullable = false, updatable = false)
    private UUID activityId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Status status;

    @Column(name = "upload_key", nullable = false, updatable = false)
    private String uploadKey;

    @Column(name = "object_key", nullable = false, updatable = false)
    private String objectKey;

    @Column(name = "content_type", nullable = false, updatable = false)
    private String contentType;

    @Column(name = "size_bytes", nullable = false, updatable = false)
    private long sizeBytes;

    /** The upload link has expired and nothing is left in the temporary place. */
    @Column(name = "upload_removed", nullable = false)
    private boolean uploadRemoved;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Version
    private long version;

    protected ActivityPhoto() {
        // for JPA
    }

    public static ActivityPhoto announce(UUID activityId, String contentType, long sizeBytes, Instant now) {
        if (!CONTENT_TYPES.contains(contentType) || sizeBytes < 1 || sizeBytes > MAX_SIZE_BYTES) {
            throw invalid();
        }
        ActivityPhoto photo = new ActivityPhoto();
        photo.id = UUID.randomUUID();
        photo.activityId = activityId;
        photo.status = Status.AWAITING_UPLOAD;
        photo.uploadKey = "uploads/" + UUID.randomUUID();
        photo.objectKey = "photos/" + UUID.randomUUID();
        photo.contentType = contentType;
        photo.sizeBytes = sizeBytes;
        photo.createdAt = now;
        return photo;
    }

    public static ActivityDomainException invalid() {
        return new ActivityDomainException("INVALID_PHOTO", "Only JPEG, PNG and WebP photos of at most 15 MB");
    }

    /** Only one call may check a file, so its content cannot change between the check and the result. */
    public void startCheck() {
        move(Status.AWAITING_UPLOAD, Status.CHECKING);
    }

    public void uploadNotFound() {
        move(Status.CHECKING, Status.AWAITING_UPLOAD);
    }

    public void accept() {
        move(Status.CHECKING, Status.READY);
    }

    /** The files go first, then this row. */
    public void startDeletion() {
        status = Status.DELETING;
    }

    public void uploadRemoved() {
        uploadRemoved = true;
    }

    private void move(Status from, Status to) {
        if (status != from) {
            throw new ActivityDomainException("PHOTO_STATE_CONFLICT", "This upload is already being processed");
        }
        status = to;
    }

    public boolean isReady() {
        return status == Status.READY;
    }

    public UUID getId() {
        return id;
    }

    public UUID getActivityId() {
        return activityId;
    }

    public String getUploadKey() {
        return uploadKey;
    }

    public String getObjectKey() {
        return objectKey;
    }

    public String getContentType() {
        return contentType;
    }

    public long getSizeBytes() {
        return sizeBytes;
    }
}
