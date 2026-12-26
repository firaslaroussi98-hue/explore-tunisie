package tn.exploretunisia.catalog.activity.application;

import org.springframework.data.domain.Pageable;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.exploretunisia.catalog.activity.adapter.in.web.dto.ActivityWorkResponse;
import tn.exploretunisia.catalog.activity.adapter.in.web.dto.ActivityWorkSummary;
import tn.exploretunisia.catalog.activity.adapter.out.persistence.ActivityPhotoRepository;
import tn.exploretunisia.catalog.activity.adapter.out.persistence.ActivityRepository;
import tn.exploretunisia.catalog.activity.adapter.out.persistence.ActivityRevisionRepository;
import tn.exploretunisia.catalog.activity.domain.Activity;
import tn.exploretunisia.catalog.activity.domain.ActivityAction;
import tn.exploretunisia.catalog.activity.domain.ActivityContent;
import tn.exploretunisia.catalog.activity.domain.ActivityDomainException;
import tn.exploretunisia.catalog.activity.domain.ActivityRevision;
import tn.exploretunisia.catalog.activity.domain.ActivityStatus;
import tn.exploretunisia.catalog.category.adapter.out.persistence.CategoryRepository;
import tn.exploretunisia.catalog.category.domain.Category;
import tn.exploretunisia.catalog.destination.adapter.out.persistence.DestinationRepository;
import tn.exploretunisia.catalog.destination.domain.Destination;
import tn.exploretunisia.commons.error.ResourceNotFoundException;
import tn.exploretunisia.commons.security.CurrentPrincipal;
import tn.exploretunisia.commons.web.PageResponse;

import java.text.Normalizer;
import java.time.Clock;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;

/** What a provider does with their own activities. Nothing here changes what travelers see, except archiving. */
@Service
public class ActivityEditor {

    private final ActivityRepository activities;
    private final ActivityRevisionRepository revisions;
    private final ActivityPhotoRepository photos;
    private final CategoryRepository categories;
    private final DestinationRepository destinations;
    private final ActivityWork work;
    private final ActivityEvents events;
    private final CurrentPrincipal currentPrincipal;
    private final Clock clock;

    public ActivityEditor(ActivityRepository activities, ActivityRevisionRepository revisions,
                          ActivityPhotoRepository photos, CategoryRepository categories,
                          DestinationRepository destinations, ActivityWork work, ActivityEvents events,
                          CurrentPrincipal currentPrincipal, Clock clock) {
        this.activities = activities;
        this.revisions = revisions;
        this.photos = photos;
        this.categories = categories;
        this.destinations = destinations;
        this.work = work;
        this.events = events;
        this.currentPrincipal = currentPrincipal;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public PageResponse<ActivityWorkSummary> list(Pageable pageable) {
        return work.list(activities.findByProviderId(currentPrincipal.providerId(), pageable));
    }

    @Transactional(readOnly = true)
    public ActivityWorkResponse get(UUID id) {
        return work.read(activities.findById(id).filter(this::isOwn).orElseThrow(() -> notFound(id)));
    }

    @Transactional
    public ActivityWorkResponse create(ActivityContent content) {
        Instant now = Instant.now(clock);
        requireUsable(content, null);
        Activity activity = activities.saveAndFlush(Activity.createDraft(currentPrincipal.providerId(),
                newSlug(content), content.categoryId(), content.destinationId(), now));
        revisions.save(ActivityRevision.start(activity.getId(), content, now));
        remember(activity, ActivityAction.CREATED, null, now);
        return work.show(activity);
    }

    @Transactional
    public ActivityWorkResponse save(UUID id, Long version, ActivityContent content) {
        Instant now = Instant.now(clock);
        Activity activity = lockOwn(id, version);
        activity.requireOpen();
        requireUsable(content, id);
        revisions.findOpen(id).ifPresentOrElse(open -> open.edit(content),
                () -> revisions.save(ActivityRevision.start(id, content, now)));
        activity.edited(now);
        return work.show(activity);
    }

    @Transactional
    public ActivityWorkResponse submit(UUID id, Long version) {
        Instant now = Instant.now(clock);
        Activity activity = lockOwn(id, version);
        ActivityStatus before = activity.getStatus();
        ActivityRevision open = requireRevision(id);
        // A category may have been closed since the draft was saved.
        requireUsable(open.getContent(), id);
        open.submit(now);
        activity.submitted(now);
        remember(activity, ActivityAction.SUBMITTED, before, now);
        return work.show(activity);
    }

    @Transactional
    public ActivityWorkResponse withdraw(UUID id, Long version) {
        Instant now = Instant.now(clock);
        Activity activity = lockOwn(id, version);
        ActivityStatus before = activity.getStatus();
        requireRevision(id).withdraw();
        activity.withdrawn(now);
        remember(activity, ActivityAction.WITHDRAWN, before, now);
        return work.show(activity);
    }

    /** Back to the published version. A first version has nothing to go back to: it can only be archived. */
    @Transactional
    public ActivityWorkResponse discard(UUID id, Long version) {
        Instant now = Instant.now(clock);
        Activity activity = lockOwn(id, version);
        ActivityRevision open = requireRevision(id);
        if (!activity.wasPublished()) {
            throw nothingToChange();
        }
        open.requireEditable();
        revisions.delete(open);
        activity.edited(now);
        remember(activity, ActivityAction.DISCARDED, activity.getStatus(), now);
        return work.show(activity);
    }

    /** For good. Sessions and bookings are booking-service's business; the event tells it. */
    @Transactional
    public ActivityWorkResponse archive(UUID id, Long version) {
        Instant now = Instant.now(clock);
        Activity activity = lockOwn(id, version);
        ActivityStatus before = activity.getStatus();
        activity.archive(now);
        revisions.findOpen(id).filter(ActivityRevision::isPending).ifPresent(ActivityRevision::withdraw);
        remember(activity, ActivityAction.ARCHIVED, before, now);
        if (activity.wasPublished()) {
            events.publish("activity.archived.v1", activity);
        }
        return work.show(activity);
    }

    /** Someone else's activity does not exist. */
    Activity lockOwn(UUID id) {
        return activities.lock(id).filter(this::isOwn).orElseThrow(() -> notFound(id));
    }

    private Activity lockOwn(UUID id, Long version) {
        Activity activity = lockOwn(id);
        requireVersion(activity, version);
        return activity;
    }

    /** Two open tabs, or a decision about something that changed since it was read. */
    static void requireVersion(Activity activity, Long read) {
        if (read == null || read != activity.getVersion()) {
            throw new ObjectOptimisticLockingFailureException(Activity.class, activity.getId());
        }
    }

    private boolean isOwn(Activity activity) {
        return activity.getProviderId().equals(currentPrincipal.providerId());
    }

    private ActivityRevision requireRevision(UUID id) {
        return revisions.findOpen(id).orElseThrow(ActivityEditor::nothingToChange);
    }

    private void requireUsable(ActivityContent content, UUID activityId) {
        if (categories.findById(content.categoryId()).filter(Category::isActive).isEmpty()) {
            throw new ActivityDomainException("CATEGORY_UNAVAILABLE", "This category cannot be chosen");
        }
        if (destinations.findById(content.destinationId()).filter(Destination::isActive).isEmpty()) {
            throw new ActivityDomainException("DESTINATION_UNAVAILABLE", "This destination cannot be chosen");
        }
        long usable = photos.findAllById(content.photos()).stream()
                .filter(photo -> photo.getActivityId().equals(activityId) && photo.isReady()).count();
        if (usable != content.photos().size()) {
            throw new ActivityDomainException("PHOTO_MISSING", "A photo of this version is no longer available");
        }
    }

    private void remember(Activity activity, ActivityAction action, ActivityStatus before, Instant now) {
        work.remember(activity, action, before, currentPrincipal.subject(), null, now);
    }

    /** Readable when the title has Latin letters; the random end keeps it unique. */
    private static String newSlug(ActivityContent content) {
        String title = content.original() == null || content.original().title() == null
                ? "" : content.original().title();
        String readable = Normalizer.normalize(title, Normalizer.Form.NFD).replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", " ").strip().replace(' ', '-');
        readable = readable.length() > 60 ? readable.substring(0, 60).replaceAll("-+$", "") : readable;
        return (readable.isEmpty() ? "activity" : readable) + "-" + UUID.randomUUID().toString().substring(0, 8);
    }

    private static ActivityDomainException nothingToChange() {
        return new ActivityDomainException("NOTHING_TO_CHANGE", "This activity has no version to do this with");
    }

    private static ResourceNotFoundException notFound(UUID id) {
        return new ResourceNotFoundException("Activity", id);
    }
}
