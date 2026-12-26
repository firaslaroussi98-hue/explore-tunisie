package tn.exploretunisia.identity.provider.domain;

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

/** A private file of an application. Only its description is stored here. */
@Entity
@Table(name = "provider_document")
public class ProviderDocument {

    public static final long MAX_SIZE_BYTES = 10L * 1024 * 1024;
    public static final Set<String> CONTENT_TYPES = Set.of("application/pdf", "image/jpeg", "image/png");

    public enum Status { AWAITING_UPLOAD, CHECKING, READY, DELETING }

    @Id
    private UUID id;
    @Column(name = "application_id", nullable = false, updatable = false)
    private UUID applicationId;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false)
    private DocumentType type;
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
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
    /** The upload link has expired and nothing is left in the temporary place. */
    @Column(name = "upload_removed", nullable = false)
    private boolean uploadRemoved;
    @Version
    private long version;

    protected ProviderDocument() {
        // for JPA
    }

    public static ProviderDocument announce(UUID applicationId, DocumentType type, String contentType,
                                            long sizeBytes, Instant now) {
        if (!CONTENT_TYPES.contains(contentType)) {
            throw new ProviderDomainException("INVALID_DOCUMENT", "Only PDF, JPEG and PNG files are accepted");
        }
        if (sizeBytes < 1 || sizeBytes > MAX_SIZE_BYTES) {
            throw new ProviderDomainException("INVALID_DOCUMENT", "A document has at most 10 MB");
        }
        ProviderDocument document = new ProviderDocument();
        document.id = UUID.randomUUID();
        document.applicationId = applicationId;
        document.type = type;
        document.status = Status.AWAITING_UPLOAD;
        // Random keys: nothing about the person or the business appears in the storage.
        document.uploadKey = "uploads/" + UUID.randomUUID();
        document.objectKey = "documents/" + UUID.randomUUID();
        document.contentType = contentType;
        document.sizeBytes = sizeBytes;
        document.createdAt = now;
        return document;
    }

    /** Only one call may check a file, so its content cannot change between the check and the result. */
    public void startCheck() {
        if (status != Status.AWAITING_UPLOAD) {
            throw new ProviderDomainException("DOCUMENT_STATE_CONFLICT", "This upload is already being processed");
        }
        status = Status.CHECKING;
    }

    public void uploadNotFound() {
        status = Status.AWAITING_UPLOAD;
    }

    public void accept() {
        if (status != Status.CHECKING) {
            throw new ProviderDomainException("DOCUMENT_STATE_CONFLICT", "This document was not checked");
        }
        status = Status.READY;
    }

    /** Comes before the removal of the files, so a document being removed no longer counts for a submission. */
    public void startDeletion() {
        if (status == Status.CHECKING) {
            throw new ProviderDomainException("DOCUMENT_STATE_CONFLICT", "This upload is being processed");
        }
        status = Status.DELETING;
    }

    /** Unfinished for too long, also when a check never ended. */
    public void giveUp() {
        status = Status.DELETING;
    }

    /** The checked file is not what was announced. */
    public void refuse() {
        status = Status.DELETING;
    }

    public void uploadRemoved() {
        uploadRemoved = true;
    }

    public boolean isReady() {
        return status == Status.READY;
    }

    public UUID getId() {
        return id;
    }

    public UUID getApplicationId() {
        return applicationId;
    }

    public DocumentType getType() {
        return type;
    }

    public Status getStatus() {
        return status;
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

    public Instant getCreatedAt() {
        return createdAt;
    }
}
