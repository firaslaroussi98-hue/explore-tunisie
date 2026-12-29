package tn.exploretunisia.catalog.activity.application;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.exploretunisia.catalog.activity.adapter.in.web.dto.ActivityDetailResponse;
import tn.exploretunisia.catalog.activity.adapter.in.web.dto.ActivityPosition;
import tn.exploretunisia.catalog.activity.adapter.in.web.dto.ActivitySummaryResponse;
import tn.exploretunisia.catalog.activity.adapter.in.web.dto.PhotoResponse;
import tn.exploretunisia.catalog.activity.adapter.out.persistence.ActivityRepository;
import tn.exploretunisia.catalog.activity.adapter.out.persistence.ActivityRevisionRepository;
import tn.exploretunisia.catalog.activity.adapter.out.persistence.ActivitySearch;
import tn.exploretunisia.catalog.activity.domain.Activity;
import tn.exploretunisia.catalog.activity.domain.ActivityContent;
import tn.exploretunisia.catalog.activity.domain.ActivityRevision;
import tn.exploretunisia.catalog.provider.adapter.out.persistence.ProviderCopyRepository;
import tn.exploretunisia.catalog.provider.domain.ProviderCopy;
import tn.exploretunisia.catalog.rating.adapter.out.persistence.ReviewCopies;
import tn.exploretunisia.catalog.rating.domain.Rating;
import tn.exploretunisia.commons.error.ResourceNotFoundException;
import tn.exploretunisia.commons.web.PageResponse;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** What travelers see: only approved versions, and nothing of a suspended provider. */
@Service
public class ActivityService {

    private final ActivitySearch search;
    private final ActivityRepository activities;
    private final ActivityRevisionRepository revisions;
    private final ProviderCopyRepository providers;
    private final ActivityWork work;
    private final ReviewCopies ratings;

    public ActivityService(ActivitySearch search, ActivityRepository activities, ActivityRevisionRepository revisions,
                           ProviderCopyRepository providers, ActivityWork work, ReviewCopies ratings) {
        this.search = search;
        this.activities = activities;
        this.revisions = revisions;
        this.providers = providers;
        this.work = work;
        this.ratings = ratings;
    }

    @Transactional(readOnly = true)
    public ActivityDetailResponse getPublic(UUID activityId) {
        Activity a = activities.findById(activityId)
                .filter(found -> found.getStatus().isPubliclyVisible())
                .filter(found -> providers.findById(found.getProviderId()).filter(ProviderCopy::isAway).isEmpty())
                .filter(work::mayHaveItsNights)
                .orElseThrow(() -> new ResourceNotFoundException("Activity", activityId));
        ActivityContent live = revisions.findById(a.getLiveRevisionId()).orElseThrow().getContent();
        return new ActivityDetailResponse(a.getId(), a.getProviderId(), work.providerName(a), a.getSlug(), a.getTitle(),
                a.getStatus(), live.originalLanguage(), live.texts(), a.getCategoryId(), a.getDestinationId(),
                a.getDurationMinutes(), a.getMinParticipants(), a.getMaxParticipants(), a.getPriceAmount(),
                a.getPriceCurrency(), a.getLatitude(), a.getLongitude(), live.cancellationPolicy(), live.languages(),
                live.tags(), a.getPublishedAt(), work.photosOf(live), ratings.of(List.of(activityId)).get(activityId),
                live.trip(), live.bookingNoticeHours(), live.pickup());
    }

    @Transactional(readOnly = true)
    public PageResponse<ActivitySummaryResponse> searchPublic(ActivitySearchFilter filter, int number, int size) {
        Page<UUID> page = search.find(filter, PageRequest.of(number, size));
        Map<UUID, Activity> found = activities.findAllById(page.getContent()).stream()
                .collect(Collectors.toMap(Activity::getId, Function.identity()));
        List<ActivityRevision> versions = revisions.findAllById(
                found.values().stream().map(Activity::getLiveRevisionId).toList());
        Map<UUID, ActivityContent> live = versions.stream()
                .collect(Collectors.toMap(ActivityRevision::getActivityId, ActivityRevision::getContent));
        Map<UUID, PhotoResponse> covers = work.covers(versions);
        Map<UUID, Rating> rated = ratings.of(page.getContent());
        Map<UUID, Integer> distances = filter.near() == null ? Map.of() : search.distances(page.getContent(), filter.near());
        return PageResponse.of(page.getContent().stream().map(found::get)
                        .map(activity -> summary(activity, live.get(activity.getId()), covers.get(activity.getId()),
                                rated.get(activity.getId()), distances.get(activity.getId())))
                        .toList(),
                page.getNumber(), page.getSize(), page.getTotalElements());
    }

    @Transactional(readOnly = true)
    public List<ActivityPosition> positions(ActivitySearchFilter filter) {
        return search.positions(filter);
    }

    private static ActivitySummaryResponse summary(Activity a, ActivityContent live, PhotoResponse cover, Rating rating,
                                                   Integer distance) {
        var texts = live.texts().entrySet().stream().collect(Collectors.toMap(Map.Entry::getKey,
                text -> new ActivitySummaryResponse.Text(text.getValue().title(), text.getValue().summary())));
        return new ActivitySummaryResponse(a.getId(), a.getProviderId(), a.getSlug(), live.originalLanguage(), texts,
                a.getCategoryId(), a.getDestinationId(), a.getDurationMinutes(), a.getMinParticipants(),
                a.getMaxParticipants(), a.getPriceAmount(), a.getPriceCurrency(), a.getLatitude(), a.getLongitude(),
                live.languages(), live.tags(), cover, rating, distance, a.getNights());
    }
}
