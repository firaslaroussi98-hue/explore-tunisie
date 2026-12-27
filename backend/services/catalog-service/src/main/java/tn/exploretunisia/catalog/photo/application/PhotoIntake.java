package tn.exploretunisia.catalog.photo.application;

import org.springframework.stereotype.Component;
import tn.exploretunisia.catalog.activity.adapter.in.web.dto.PhotoUploadResponse;
import tn.exploretunisia.catalog.activity.application.PhotoCopies;
import tn.exploretunisia.catalog.activity.domain.ActivityDomainException;
import tn.exploretunisia.catalog.photo.domain.StoredPhoto;
import tn.exploretunisia.commons.storage.FileScanner;
import tn.exploretunisia.commons.storage.FileSignature;
import tn.exploretunisia.commons.storage.PrivateStorage;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.time.Duration;
import java.time.Instant;
import java.util.OptionalLong;

/**
 * Receives photos the way identity-service receives documents: in a temporary place, then copied where the sender
 * cannot write, then checked. Never inside a transaction.
 */
@Component
public class PhotoIntake {

    private static final Duration UPLOAD_VALIDITY = Duration.ofMinutes(5);

    private final PrivateStorage storage;
    private final FileScanner scanner;
    private final PhotoCopies copies;

    PhotoIntake(PrivateStorage storage, FileScanner scanner, PhotoCopies copies) {
        this.storage = storage;
        this.scanner = scanner;
        this.copies = copies;
    }

    public PhotoUploadResponse allowUpload(StoredPhoto photo, Instant now) {
        PrivateStorage.Upload upload = storage.allowUpload(photo.getUploadKey(), photo.getContentType(), photo.getSizeBytes(), UPLOAD_VALIDITY);
        return new PhotoUploadResponse(photo.getId(), upload.url(), upload.headers(), now.plus(UPLOAD_VALIDITY));
    }

    /** @return false when it is not a photo that can be shown */
    public boolean copyAndCheck(StoredPhoto photo) {
        OptionalLong uploaded = storage.size(photo.getUploadKey());
        if (uploaded.isEmpty()) {
            throw new ActivityDomainException("UPLOAD_MISSING", "The file has not arrived yet");
        }
        // The size is compared before copying, so a huge file is never duplicated.
        if (uploaded.getAsLong() != photo.getSizeBytes()) {
            return false;
        }
        storage.copy(photo.getUploadKey(), photo.getObjectKey());
        return storage.size(photo.getObjectKey()).orElse(0) == photo.getSizeBytes()
                && FileSignature.matches(photo.getContentType(),
                storage.firstBytes(photo.getObjectKey(), FileSignature.LENGTH))
                && isHarmless(photo.getObjectKey())
                && copies.canShow(photo.getObjectKey());
    }

    /** Before imgproxy opens it. The copy, which the provider cannot change any more. */
    private boolean isHarmless(String key) {
        try (InputStream file = storage.open(key)) {
            return scanner.isHarmless(file);
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    public void removeUpload(StoredPhoto photo) {
        storage.delete(photo.getUploadKey());
    }

    public void removeFiles(StoredPhoto photo) {
        removeUpload(photo);
        storage.delete(photo.getObjectKey());
    }
}
