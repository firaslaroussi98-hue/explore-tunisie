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
import tn.exploretunisia.catalog.photo.application.PhotoIntake;
import tn.exploretunisia.commons.error.ResourceNotFoundException;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * The photos of activities. The storage is never called inside a transaction.
 *
 * <p>A photo has no "delete": it goes when no public or open version uses it any more.</p>
 */
@Service
public class ActivityPhotoService {

    private static final Logger log = LoggerFactory.getLogger(ActivityPhotoService.class);
    /** Well after the upload link stopped working, so nothing can arrive later. */
    private static final Duration UNFINISHED_AFTER = Duration.ofHours(1);
    /** Long enough to finish writing and save. */
    private static final Duration UNUSED_AFTER = Duration.ofHours(24);
    /** Includes unused ones until their cleanup, which limits how much one provider can upload. */
    private static final int MAX_STORED = 40;

    private final ActivityEditor editor;
    private final ActivityRepository activities;
    private final ActivityPhotoRepository photos;
    private final PhotoIntake intake;
    private final PhotoCopies copies;
    private final Clock clock;
    private final TransactionTemplate tx;

    public ActivityPhotoService(ActivityEditor editor, ActivityRepository activities, ActivityPhotoRepository photos,
                                PhotoIntake intake, PhotoCopies copies, Clock clock,
                                PlatformTransactionManager transactions) {
        this.editor = editor;
        this.activities = activities;
        this.photos = photos;
        this.intake = intake;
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
        return intake.allowUpload(photo, now);
    }

    public PhotoResponse complete(UUID activityId, UUID photoId) {
        ActivityPhoto photo = changeOwn(activityId, photoId, ActivityPhoto::startCheck);
        boolean valid;
        try {
            valid = intake.copyAndCheck(photo);
        } catch (RuntimeException ex) {
            // Not arrived, or the storage is down: the provider may try again.
            change(photoId, ActivityPhoto::uploadNotFound);
            throw ex;
        }
        if (!valid) {
            change(photoId, ActivityPhoto::startDeletion);
            quietly(photo, () -> intake.removeFiles(photo));
            throw ActivityPhoto.invalid();
        }
        changeOwn(activityId, photoId, ActivityPhoto::accept);
        quietly(photo, () -> intake.removeUpload(photo));
        PhotoCopies.Links links = copies.links(photo.getObjectKey());
        return new PhotoResponse(photoId, links.small(), links.medium(), links.large());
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
                    intake.removeUpload(photo);
                    change(photo.getId(), ActivityPhoto::uploadRemoved);
                } else if (giveUp(photo)) {
                    // The files go first: if that fails, the row stays and the next cleanup finds it again.
                    intake.removeFiles(photo);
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

    private static void quietly(ActivityPhoto photo, Runnable work) {
        try {
            work.run();
        } catch (RuntimeException ex) {
            log.warn("The files of photo {} could not be removed; will retry", photo.getId(), ex);
        }
    }
}
