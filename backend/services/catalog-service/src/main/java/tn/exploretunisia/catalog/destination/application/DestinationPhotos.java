package tn.exploretunisia.catalog.destination.application;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Limit;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tn.exploretunisia.catalog.activity.adapter.in.web.dto.PhotoUploadResponse;
import tn.exploretunisia.catalog.activity.application.PhotoCopies;
import tn.exploretunisia.catalog.activity.domain.ActivityDomainException;
import tn.exploretunisia.catalog.destination.adapter.in.web.dto.DestinationPhotoContent;
import tn.exploretunisia.catalog.destination.adapter.in.web.dto.DestinationPhotoResponse;
import tn.exploretunisia.catalog.destination.adapter.out.persistence.DestinationPhotoRepository;
import tn.exploretunisia.catalog.destination.adapter.out.persistence.DestinationRepository;
import tn.exploretunisia.catalog.destination.domain.DestinationPhoto;
import tn.exploretunisia.catalog.photo.application.PhotoIntake;
import tn.exploretunisia.commons.audit.AuditRecorder;
import tn.exploretunisia.commons.error.ResourceNotFoundException;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/** Administrators add the photos of a destination on a page, without a developer. The storage is never called inside a transaction. */
@Service
public class DestinationPhotos {

    private static final Logger log = LoggerFactory.getLogger(DestinationPhotos.class);
    private static final String TARGET = "Destination";
    private static final int MOST = 20;
    /** Well after the upload link stopped working. */
    private static final Duration UNFINISHED_AFTER = Duration.ofHours(1);

    private final DestinationRepository destinations;
    private final DestinationPhotoRepository photos;
    private final PhotoIntake intake;
    private final PhotoCopies copies;
    private final AuditRecorder audit;
    private final Clock clock;
    private final TransactionTemplate tx;

    DestinationPhotos(DestinationRepository destinations, DestinationPhotoRepository photos, PhotoIntake intake, PhotoCopies copies,
                      AuditRecorder audit, Clock clock, PlatformTransactionManager transactions) {
        this.destinations = destinations;
        this.photos = photos;
        this.intake = intake;
        this.copies = copies;
        this.audit = audit;
        this.clock = clock;
        this.tx = new TransactionTemplate(transactions);
    }

    /** What travelers see, in its order. */
    public Map<UUID, List<DestinationPhotoResponse>> shown(Collection<UUID> of) {
        return photos.findShown(of).stream().collect(Collectors.groupingBy(DestinationPhoto::getDestinationId,
                Collectors.mapping(this::view, Collectors.toList())));
    }

    public List<DestinationPhotoResponse> list(UUID destination) {
        requireDestination(destination);
        return photos.findShown(List.of(destination)).stream().map(this::view).toList();
    }

    public PhotoUploadResponse announce(UUID destination, String contentType, long sizeBytes, DestinationPhotoContent content) {
        Instant now = Instant.now(clock);
        DestinationPhoto photo = tx.execute(status -> {
            requireDestination(destination);
            if (photos.countByDestinationIdAndValidToIsNull(destination) >= MOST) {
                throw new ActivityDomainException("TOO_MANY_UPLOADS", "A destination has at most " + MOST + " photos");
            }
            return photos.save(new DestinationPhoto(destination, contentType, sizeBytes, content.credit(), content.sortOrder(), now));
        });
        return intake.allowUpload(photo, now);
    }

    public DestinationPhotoResponse complete(UUID destination, UUID id) {
        DestinationPhoto photo = tx.execute(status -> change(find(destination, id), DestinationPhoto::startCheck));
        boolean valid;
        try {
            valid = intake.copyAndCheck(photo);
        } catch (RuntimeException ex) {
            // Not arrived, or the storage is down: it may be tried again.
            tx.executeWithoutResult(status -> change(find(destination, id), DestinationPhoto::uploadNotFound));
            throw ex;
        }
        if (!valid) {
            // The next cleanup removes the files and the row.
            tx.executeWithoutResult(status -> change(find(destination, id), DestinationPhoto::startDeletion));
            throw DestinationPhoto.invalid();
        }
        DestinationPhoto ready = tx.execute(status -> {
            audit.record("DESTINATION_PHOTO_ADDED", TARGET, destination, id.toString());
            return change(find(destination, id), DestinationPhoto::accept);
        });
        return view(ready);
    }

    public DestinationPhotoResponse describe(UUID destination, UUID id, long version, DestinationPhotoContent content) {
        return view(tx.execute(status -> {
            DestinationPhoto photo = findShown(destination, id);
            if (photo.getVersion() != version) {
                throw new ObjectOptimisticLockingFailureException(DestinationPhoto.class, id);
            }
            audit.record("DESTINATION_PHOTO_CHANGED", TARGET, destination, id.toString());
            return change(photo, one -> one.describe(content.credit(), content.sortOrder()));
        }));
    }

    public void end(UUID destination, UUID id) {
        tx.executeWithoutResult(status -> {
            DestinationPhoto photo = findShown(destination, id);
            audit.record("DESTINATION_PHOTO_REMOVED", TARGET, destination, id.toString());
            change(photo, one -> one.end(Instant.now(clock)));
        });
    }

    @Scheduled(fixedDelayString = "${etx.storage.cleanup-interval:PT15M}", initialDelayString = "PT1M")
    public void cleanUp() {
        for (DestinationPhoto photo : photos.unfinished(Instant.now(clock).minus(UNFINISHED_AFTER), Limit.of(100))) {
            try {
                if (photo.isReady()) {
                    intake.removeUpload(photo);
                    tx.executeWithoutResult(status -> photos.findById(photo.getId()).ifPresent(DestinationPhoto::uploadRemoved));
                } else if (giveUp(photo.getId())) {
                    // The files go first: if that fails, the row stays and the next cleanup finds it again.
                    intake.removeFiles(photo);
                    photos.deleteById(photo.getId());
                }
            } catch (RuntimeException ex) {
                log.warn("The files of photo {} could not be removed; will retry", photo.getId(), ex);
            }
        }
    }

    /** @return false when it was finished since the list was read */
    private boolean giveUp(UUID id) {
        return Boolean.TRUE.equals(tx.execute(status -> photos.findById(id).filter(photo -> !photo.isReady()).map(photo -> {
            change(photo, DestinationPhoto::startDeletion);
            return true;
        }).orElse(false)));
    }

    private void requireDestination(UUID id) {
        if (!destinations.existsById(id)) {
            throw new ResourceNotFoundException(TARGET, id);
        }
    }

    private DestinationPhoto find(UUID destination, UUID id) {
        return photos.findById(id).filter(photo -> photo.getDestinationId().equals(destination))
                .orElseThrow(() -> new ResourceNotFoundException("Photo", id));
    }

    private DestinationPhoto findShown(UUID destination, UUID id) {
        DestinationPhoto photo = find(destination, id);
        if (!photo.isReady() || photo.hasEnded()) {
            throw new ResourceNotFoundException("Photo", id);
        }
        return photo;
    }

    private DestinationPhoto change(DestinationPhoto photo, Consumer<DestinationPhoto> change) {
        change.accept(photo);
        return photos.saveAndFlush(photo);
    }

    private DestinationPhotoResponse view(DestinationPhoto photo) {
        return DestinationPhotoResponse.of(photo, copies.links(photo.getObjectKey()));
    }
}
