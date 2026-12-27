package tn.exploretunisia.catalog.activity.application;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Limit;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tn.exploretunisia.catalog.activity.adapter.in.web.dto.PhotoResponse;
import tn.exploretunisia.catalog.activity.adapter.in.web.dto.PhotoUploadResponse;
import tn.exploretunisia.catalog.activity.adapter.out.persistence.ActivityPhotoRepository;
import tn.exploretunisia.catalog.activity.adapter.out.persistence.ActivityRepository;
import tn.exploretunisia.catalog.activity.domain.ActivityDomainException;
import tn.exploretunisia.catalog.activity.domain.ActivityPhoto;
import tn.exploretunisia.commons.error.ResourceNotFoundException;
import tn.exploretunisia.commons.storage.FileScanner;
import tn.exploretunisia.commons.storage.FileSignature;
import tn.exploretunisia.commons.storage.PrivateStorage;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.OptionalLong;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Uploads photos the way identity-service uploads documents: to a temporary place, then copied where the
 * provider cannot write, then checked. The storage is never called inside a transaction.
 *
 * <p>A photo has no "delete": it goes when no public or open version uses it any more.</p>
 */
@Service
public class ActivityPhotoService {

    private static final Logger log = LoggerFactory.getLogger(ActivityPhotoService.class);
    private static final Duration UPLOAD_VALIDITY = Duration.ofMinutes(5);
    /** Well after the upload link stopped working, so nothing can arrive later. */
    private static final Duration UNFINISHED_AFTER = Duration.ofHours(1);
    /** Long enough to finish writing and save. */
    private static final Duration UNUSED_AFTER = Duration.ofHours(24);
    /** Includes unused ones until their cleanup, which limits how much one provider can upload. */
    private static final int MAX_STORED = 40;

    private final ActivityEditor editor;
    private final ActivityRepository activities;
    private final ActivityPhotoRepository photos;
    private final PrivateStorage storage;
    private final FileScanner scanner;
    private final PhotoCopies copies;
    private final Clock clock;
    private final TransactionTemplate tx;

    public ActivityPhotoService(ActivityEditor editor, ActivityRepository activities, ActivityPhotoRepository photos,
                                PrivateStorage storage, FileScanner scanner, PhotoCopies copies, Clock clock,
                                PlatformTransactionManager transactions) {
        this.editor = editor;
        this.activities = activities;
        this.photos = photos;
        this.storage = storage;
        this.scanner = scanner;
        this.copies = copies;
        this.clock = clock;
        this.tx = new TransactionTemplate(transactions);
    }

    public PhotoUploadResponse announce(UUID activityId, String contentType, long sizeBytes) {
        Instant now = Instant.now(clock);
        ActivityPhoto photo = tx.execute(status -> {
            editor.lockOwn(activityId).requireOpen();
            if (photos.countByActivityId(activityId) >= MAX_STORED) {
                throw new ActivityDomainException("TOO_MANY_UPLOADS", "Too many photos were sent; try again tomorrow");
            }
            return photos.save(ActivityPhoto.announce(activityId, contentType, sizeBytes, now));
        });
        PrivateStorage.Upload upload = storage.allowUpload(photo.getUploadKey(), contentType, sizeBytes, UPLOAD_VALIDITY);
        return new PhotoUploadResponse(photo.getId(), upload.url(), upload.headers(), now.plus(UPLOAD_VALIDITY));
    }

    public PhotoResponse complete(UUID activityId, UUID photoId) {
        ActivityPhoto photo = changeOwn(activityId, photoId, ActivityPhoto::startCheck);
        boolean valid;
        try {
            valid = copyAndCheck(photo);
        } catch (RuntimeException ex) {
            // Not arrived, or the storage is down: the provider may try again.
            change(photoId, ActivityPhoto::uploadNotFound);
            throw ex;
        }
        if (!valid) {
            change(photoId, ActivityPhoto::startDeletion);
            quietly(photo, () -> removeFiles(photo));
            throw ActivityPhoto.invalid();
        }
        changeOwn(activityId, photoId, ActivityPhoto::accept);
        quietly(photo, () -> storage.delete(photo.getUploadKey()));
        PhotoCopies.Links links = copies.links(photo.getObjectKey());
        return new PhotoResponse(photoId, links.small(), links.medium(), links.large());
    }

    private boolean copyAndCheck(ActivityPhoto photo) {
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

    @Scheduled(fixedDelayString = "${etx.storage.cleanup-interval:PT15M}", initialDelayString = "PT1M")
    public void cleanUp() {
        Instant now = Instant.now(clock);
        for (UUID id : photos.unused(now.minus(UNUSED_AFTER))) {
            tx.executeWithoutResult(status -> photos.findById(id).ifPresent(photo -> {
                // With the lock no version can start using it, so the second look is final.
                activities.lock(photo.getActivityId());
                if (photos.unused(now.minus(UNUSED_AFTER)).contains(id)) {
                    photo.startDeletion();
                }
            }));
        }
        for (ActivityPhoto photo : photos.unfinished(now.minus(UNFINISHED_AFTER), Limit.of(100))) {
            quietly(photo, () -> {
                if (photo.isReady()) {
                    storage.delete(photo.getUploadKey());
                    change(photo.getId(), ActivityPhoto::uploadRemoved);
                } else if (giveUp(photo)) {
                    // The files go first: if that fails, the row stays and the next cleanup finds it again.
                    removeFiles(photo);
                    photos.deleteById(photo.getId());
                }
            });
        }
    }

    /** False when the provider finished this photo since the list was read. */
    private boolean giveUp(ActivityPhoto unfinished) {
        return Boolean.TRUE.equals(tx.execute(status -> {
            activities.lock(unfinished.getActivityId());
            return photos.findById(unfinished.getId()).filter(photo -> !photo.isReady()).map(photo -> {
                photo.startDeletion();
                return true;
            }).orElse(false);
        }));
    }

    private ActivityPhoto changeOwn(UUID activityId, UUID photoId, Consumer<ActivityPhoto> change) {
        return tx.execute(status -> {
            editor.lockOwn(activityId);
            ActivityPhoto photo = photos.findById(photoId)
                    .filter(found -> found.getActivityId().equals(activityId))
                    .orElseThrow(() -> new ResourceNotFoundException("Photo", photoId));
            change.accept(photo);
            return photos.save(photo);
        });
    }

    private void change(UUID photoId, Consumer<ActivityPhoto> change) {
        tx.executeWithoutResult(status -> photos.findById(photoId).ifPresent(change));
    }

    private void removeFiles(ActivityPhoto photo) {
        storage.delete(photo.getUploadKey());
        storage.delete(photo.getObjectKey());
    }

    private static void quietly(ActivityPhoto photo, Runnable work) {
        try {
            work.run();
        } catch (RuntimeException ex) {
            log.warn("The files of photo {} could not be removed; will retry", photo.getId(), ex);
        }
    }
}
