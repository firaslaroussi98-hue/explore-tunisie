package tn.exploretunisia.catalog.activity.application;

import org.springframework.data.domain.Page;
import org.springframework.stereotype.Component;
import tn.exploretunisia.catalog.activity.adapter.in.web.dto.ActivityWorkResponse;
import tn.exploretunisia.catalog.activity.adapter.in.web.dto.ActivityWorkSummary;
import tn.exploretunisia.catalog.activity.adapter.in.web.dto.PhotoResponse;
import tn.exploretunisia.catalog.activity.adapter.out.persistence.ActivityPhotoRepository;
import tn.exploretunisia.catalog.activity.adapter.out.persistence.ActivityRepository;
import tn.exploretunisia.catalog.activity.adapter.out.persistence.ActivityRevisionRepository;
import tn.exploretunisia.catalog.activity.adapter.out.persistence.ActivityStatusHistoryRepository;
import tn.exploretunisia.catalog.activity.domain.Activity;
import tn.exploretunisia.catalog.activity.domain.ActivityAction;
import tn.exploretunisia.catalog.activity.domain.ActivityContent;
import tn.exploretunisia.catalog.activity.domain.ActivityDomainException;
import tn.exploretunisia.catalog.activity.domain.ActivityPhoto;
import tn.exploretunisia.catalog.activity.domain.ActivityRevision;
import tn.exploretunisia.catalog.activity.domain.ActivityStatus;
import tn.exploretunisia.catalog.activity.domain.ActivityStatusHistory;
import tn.exploretunisia.catalog.provider.adapter.out.persistence.ProviderCopyRepository;
import tn.exploretunisia.catalog.provider.domain.ProviderCopy;
import tn.exploretunisia.commons.web.PageResponse;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** What providers and staff share: the history of an activity and how its versions are shown to them. */
@Component
class ActivityWork {

    private final ActivityRepository activities;
    private final ActivityRevisionRepository revisions;
    private final ActivityPhotoRepository photos;
    private final ActivityStatusHistoryRepository history;
    private final ProviderCopyRepository providers;
    private final PhotoCopies copies;

    ActivityWork(ActivityRepository activities, ActivityRevisionRepository revisions, ActivityPhotoRepository photos,
                 ActivityStatusHistoryRepository history, ProviderCopyRepository providers, PhotoCopies copies) {
        this.activities = activities;
        this.revisions = revisions;
        this.photos = photos;
        this.history = history;
        this.providers = providers;
        this.copies = copies;
    }

    /** Trips with nights are only for providers whose licence staff have checked. */
    void requireMayOffer(Activity activity, ActivityContent content) {
        if (content.nights() > 0 && !staysAllowed(activity)) {
            throw new ActivityDomainException("STAYS_NOT_ALLOWED", "The team has not checked a licence for trips with nights");
        }
    }

    boolean mayHaveItsNights(Activity activity) {
        return activity.getNights() == 0 || staysAllowed(activity);
    }

    private boolean staysAllowed(Activity activity) {
        return providers.findById(activity.getProviderId()).filter(ProviderCopy::isStaysAllowed).isPresent();
    }

    void remember(Activity activity, ActivityAction action, ActivityStatus before, String actor, String reason,
                  Instant now) {
        history.save(ActivityStatusHistory.record(activity.getId(), action, before, activity.getStatus(), actor,
                reason, now));
    }

    ActivityWorkResponse show(Activity changed) {
        // Written first, so the answer carries the version of this change.
        Activity activity = activities.saveAndFlush(changed);
        return read(activity);
    }

    ActivityWorkResponse read(Activity activity) {
        ActivityContent live = activity.wasPublished()
                ? revisions.findById(activity.getLiveRevisionId()).orElseThrow().getContent() : null;
        ActivityWorkResponse.Open open = revisions.findOpen(activity.getId())
                .map(revision -> new ActivityWorkResponse.Open(revision.getStatus(), revision.getContent(),
                        revision.getDecisionReason(), revision.getSubmittedAt()))
                .orElse(null);
        return new ActivityWorkResponse(activity.getId(), activity.getProviderId(), providerName(activity),
                activity.getStatus(), activity.getVersion(), activity.getPublishedAt(), live, open,
                photos.findByActivityIdOrderByCreatedAt(activity.getId()).stream()
                        .filter(ActivityPhoto::isReady).map(this::photo).toList(),
                history.findByActivityIdOrderByChangedAtAsc(activity.getId()).stream()
                        .map(event -> new ActivityWorkResponse.Event(event.getAction(), event.getReason(),
                                event.getChangedAt()))
                        .toList());
    }

    PageResponse<ActivityWorkSummary> list(Page<Activity> page) {
        List<Activity> found = page.getContent();
        Map<UUID, ActivityRevision> open = revisions.findOpen(found.stream().map(Activity::getId).toList()).stream()
                .collect(Collectors.toMap(ActivityRevision::getActivityId, Function.identity()));
        Map<UUID, ActivityRevision> live = revisions.findAllById(found.stream().filter(Activity::wasPublished)
                        .map(Activity::getLiveRevisionId).toList()).stream()
                .collect(Collectors.toMap(ActivityRevision::getActivityId, Function.identity()));
        Map<UUID, PhotoResponse> covers = covers(found.stream()
                .map(activity -> open.getOrDefault(activity.getId(), live.get(activity.getId()))).toList());
        return PageResponse.of(found.stream().map(activity -> {
            Optional<ActivityRevision> changing = Optional.ofNullable(open.get(activity.getId()));
            ActivityContent content = changing.orElseGet(() -> live.get(activity.getId())).getContent();
            return new ActivityWorkSummary(activity.getId(), providerName(activity), activity.getStatus(),
                    changing.map(ActivityRevision::getStatus).orElse(null), activity.wasPublished(),
                    content.original() == null ? null : content.original().title(), content.durationMinutes(),
                    content.priceAmount(), ActivityContent.CURRENCY,
                    changing.map(ActivityRevision::getSubmittedAt).orElse(null), covers.get(activity.getId()));
        }).toList(), page.getNumber(), page.getSize(), page.getTotalElements());
    }

    /** The first photo of each version, by activity. */
    Map<UUID, PhotoResponse> covers(List<ActivityRevision> versions) {
        List<UUID> first = versions.stream().map(ActivityRevision::getContent)
                .filter(content -> !content.photos().isEmpty()).map(content -> content.photos().getFirst()).toList();
        return photos.findAllById(first).stream()
                .collect(Collectors.toMap(ActivityPhoto::getActivityId, this::photo, (one, other) -> one));
    }

    /** In the order of the version. */
    List<PhotoResponse> photosOf(ActivityContent content) {
        Map<UUID, ActivityPhoto> found = photos.findAllById(content.photos()).stream()
                .collect(Collectors.toMap(ActivityPhoto::getId, Function.identity()));
        return content.photos().stream().filter(found::containsKey).map(found::get).map(this::photo).toList();
    }

    String providerName(Activity activity) {
        return providers.findById(activity.getProviderId()).map(ProviderCopy::getBusinessName).orElse(null);
    }

    private PhotoResponse photo(ActivityPhoto photo) {
        PhotoCopies.Links links = copies.links(photo.getObjectKey());
        return new PhotoResponse(photo.getId(), links.small(), links.medium(), links.large());
    }
}
