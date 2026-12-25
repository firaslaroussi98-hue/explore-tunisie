package tn.exploretunisia.catalog.activity.application;

import org.slf4j.MDC;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.exploretunisia.catalog.activity.adapter.in.web.dto.ActivityDetailResponse;
import tn.exploretunisia.catalog.activity.adapter.in.web.dto.ActivityMediaResponse;
import tn.exploretunisia.catalog.activity.adapter.in.web.dto.ActivityStatusHistoryResponse;
import tn.exploretunisia.catalog.activity.adapter.in.web.dto.ActivitySummaryResponse;
import tn.exploretunisia.catalog.activity.adapter.in.web.dto.AttachMediaRequest;
import tn.exploretunisia.catalog.activity.adapter.in.web.dto.CreateActivityRequest;
import tn.exploretunisia.catalog.activity.adapter.in.web.dto.UpdateActivityRequest;
import tn.exploretunisia.catalog.activity.adapter.out.persistence.ActivityMediaRepository;
import tn.exploretunisia.catalog.activity.adapter.out.persistence.ActivityRepository;
import tn.exploretunisia.catalog.activity.adapter.out.persistence.ActivitySpecifications;
import tn.exploretunisia.catalog.activity.adapter.out.persistence.ActivityStatusHistoryRepository;
import tn.exploretunisia.catalog.activity.application.event.ActivityEventTypes;
import tn.exploretunisia.catalog.activity.application.event.ActivityPublishedPayload;
import tn.exploretunisia.catalog.activity.application.event.ActivitySuspendedPayload;
import tn.exploretunisia.catalog.activity.domain.Activity;
import tn.exploretunisia.catalog.activity.domain.ActivityMedia;
import tn.exploretunisia.catalog.activity.domain.ActivityStatus;
import tn.exploretunisia.catalog.activity.domain.ActivityStatusHistory;
import tn.exploretunisia.catalog.activity.domain.MediaVisibility;
import tn.exploretunisia.catalog.category.adapter.out.persistence.CategoryRepository;
import tn.exploretunisia.catalog.category.domain.Category;
import tn.exploretunisia.catalog.destination.adapter.out.persistence.DestinationRepository;
import tn.exploretunisia.catalog.provider.adapter.out.persistence.ProviderCopyRepository;
import tn.exploretunisia.catalog.provider.domain.ProviderCopy;
import tn.exploretunisia.commons.error.ResourceNotFoundException;
import tn.exploretunisia.commons.audit.AuditRecorder;
import tn.exploretunisia.commons.outbox.OutboxRecorder;
import tn.exploretunisia.commons.event.EventEnvelope;
import tn.exploretunisia.commons.web.CorrelationIdFilter;
import tn.exploretunisia.commons.web.PageResponse;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Application use cases for the activity aggregate. Orchestrates domain behavior,
 * persistence and event recording; contains no HTTP concerns.
 */
@Service
public class ActivityService {

    private static final String AGGREGATE_TYPE = "Activity";

    private final ActivityRepository activities;
    private final ActivityMediaRepository media;
    private final ActivityStatusHistoryRepository history;
    private final CategoryRepository categories;
    private final DestinationRepository destinations;
    private final ProviderCopyRepository providers;
    private final OutboxRecorder outbox;
    private final AuditRecorder audit;
    private final Clock clock;

    public ActivityService(ActivityRepository activities,
                           ActivityMediaRepository media,
                           ActivityStatusHistoryRepository history,
                           CategoryRepository categories,
                           DestinationRepository destinations,
                           ProviderCopyRepository providers,
                           OutboxRecorder outbox,
                           AuditRecorder audit,
                           Clock clock) {
        this.activities = activities;
        this.media = media;
        this.history = history;
        this.categories = categories;
        this.destinations = destinations;
        this.providers = providers;
        this.outbox = outbox;
        this.audit = audit;
        this.clock = clock;
    }

    @Transactional
    public ActivityDetailResponse createDraft(UUID providerId, CreateActivityRequest request) {
        if (activities.existsBySlug(request.slug())) {
            throw new tn.exploretunisia.catalog.activity.domain.ActivityDomainException(
                    "slug already in use: " + request.slug());
        }
        requireActiveCategory(request.categoryId());
        requireActiveDestination(request.destinationId());
        Activity activity = Activity.createDraft(providerId, request.slug(), request.categoryId(),
                request.destinationId(), now());
        activities.save(activity);
        recordHistory(activity, null, activity.getStatus(), providerId.toString(), "created");
        return detail(activity, false);
    }

    @Transactional
    public ActivityDetailResponse update(UUID activityId, UUID providerId, UpdateActivityRequest request) {
        Activity activity = requireOwned(activityId, providerId);
        activity.updateDetails(request.title(), request.summary(), request.description(), request.durationMinutes(),
                request.minParticipants(), request.maxParticipants(), request.priceAmount(), request.priceCurrency(),
                request.meetingPoint(), request.latitude(), request.longitude(), request.cancellationPolicyCode(),
                request.includedItems(), request.excludedItems(), request.requirements(), request.languages(),
                request.tags(), now());
        activities.save(activity);
        return detail(activity, true);
    }

    @Transactional
    public ActivityDetailResponse submitForReview(UUID activityId, UUID providerId) {
        Activity activity = requireOwned(activityId, providerId);
        ActivityStatus from = activity.getStatus();
        activity.submitForReview(now());
        activities.save(activity);
        recordHistory(activity, from, activity.getStatus(), providerId.toString(), "submitted for review");
        return detail(activity, true);
    }

    @Transactional
    public ActivityMediaResponse attachMedia(UUID activityId, UUID providerId, AttachMediaRequest request) {
        Activity activity = requireOwned(activityId, providerId);
        int sortOrder = request.sortOrder() != null
                ? request.sortOrder()
                : media.findByActivityIdOrderBySortOrderAsc(activity.getId()).size();
        ActivityMedia created = ActivityMedia.register(activity.getId(), request.objectKey(), request.mediaType(),
                request.mimeType(), request.sizeBytes(), sortOrder,
                request.visibility(), now());
        media.save(created);
        return ActivityMediaResponse.from(created);
    }

    @Transactional(readOnly = true)
    public ActivityDetailResponse getPublic(UUID activityId) {
        Activity activity = activities.findById(activityId)
                .filter(a -> a.getStatus().isPubliclyVisible())
                .filter(a -> providers.findById(a.getProviderId()).filter(ProviderCopy::isSuspended).isEmpty())
                .orElseThrow(() -> new ResourceNotFoundException("Activity", activityId));
        return detail(activity, false);
    }

    @Transactional(readOnly = true)
    public ActivityDetailResponse getForProvider(UUID activityId, UUID providerId) {
        return detail(requireOwned(activityId, providerId), true);
    }

    @Transactional(readOnly = true)
    public ActivityDetailResponse getForAdmin(UUID activityId) {
        Activity activity = activities.findById(activityId)
                .orElseThrow(() -> new ResourceNotFoundException("Activity", activityId));
        return detail(activity, true);
    }

    @Transactional(readOnly = true)
    public PageResponse<ActivitySummaryResponse> searchPublic(ActivitySearchFilter filter, Pageable pageable) {
        Page<Activity> page = activities.findAll(ActivitySpecifications.publicSearch(filter), pageable);
        return toPage(page);
    }

    @Transactional(readOnly = true)
    public PageResponse<ActivitySummaryResponse> listProviderActivities(UUID providerId, Pageable pageable) {
        return toPage(activities.findByProviderId(providerId, pageable));
    }

    private PageResponse<ActivitySummaryResponse> toPage(Page<Activity> page) {
        return PageResponse.of(
                page.getContent().stream().map(ActivitySummaryResponse::from).toList(),
                page.getNumber(), page.getSize(), page.getTotalElements());
    }

    @Transactional
    public ActivityDetailResponse publish(UUID activityId, String actor) {
        Activity activity = activities.findById(activityId)
                .orElseThrow(() -> new ResourceNotFoundException("Activity", activityId));
        ActivityStatus from = activity.getStatus();
        activity.publish(now());
        activities.save(activity);
        recordHistory(activity, from, activity.getStatus(), actor, "published");
        audit.record("ACTIVITY_PUBLISHED", AGGREGATE_TYPE, activityId, null);
        ActivityPublishedPayload payload = new ActivityPublishedPayload(activity.getId(), activity.getProviderId(),
                activity.getSlug(), activity.getTitle(), activity.getCategoryId(), activity.getDestinationId(),
                activity.getPriceAmount(), activity.getPriceCurrency(), activity.getPublishedAt());
        outbox.record(AGGREGATE_TYPE, activity.getId().toString(),
                EventEnvelope.of(ActivityEventTypes.ACTIVITY_PUBLISHED, 1, activity.getId().toString(),
                        currentCorrelationId(), payload));
        return detail(activity, true);
    }

    @Transactional
    public ActivityDetailResponse reject(UUID activityId, String actor, String reason) {
        Activity activity = activities.findById(activityId)
                .orElseThrow(() -> new ResourceNotFoundException("Activity", activityId));
        ActivityStatus from = activity.getStatus();
        activity.reject(now());
        activities.save(activity);
        audit.record("ACTIVITY_REJECTED", AGGREGATE_TYPE, activityId, null);
        recordHistory(activity, from, activity.getStatus(), actor, reason);
        return detail(activity, true);
    }

    @Transactional
    public ActivityDetailResponse suspend(UUID activityId, String actor, String reason) {
        Activity activity = activities.findById(activityId)
                .orElseThrow(() -> new ResourceNotFoundException("Activity", activityId));
        ActivityStatus from = activity.getStatus();
        activity.suspend(now());
        activities.save(activity);
        audit.record("ACTIVITY_SUSPENDED", AGGREGATE_TYPE, activityId, null);
        recordHistory(activity, from, activity.getStatus(), actor, reason);
        outbox.record(AGGREGATE_TYPE, activity.getId().toString(),
                EventEnvelope.of(ActivityEventTypes.ACTIVITY_SUSPENDED, 1, activity.getId().toString(),
                        currentCorrelationId(),
                        new ActivitySuspendedPayload(activity.getId(), activity.getProviderId(), activity.getTitle())));
        return detail(activity, true);
    }

    @Transactional
    public ActivityDetailResponse archive(UUID activityId, UUID providerId, String actor) {
        Activity activity = requireOwned(activityId, providerId);
        ActivityStatus from = activity.getStatus();
        activity.archive(now());
        activities.save(activity);
        recordHistory(activity, from, activity.getStatus(), actor, "archived");
        return detail(activity, true);
    }

    private Activity requireOwned(UUID activityId, UUID providerId) {
        Activity activity = activities.findById(activityId)
                .orElseThrow(() -> new ResourceNotFoundException("Activity", activityId));
        if (!activity.getProviderId().equals(providerId)) {
            throw new ResourceNotFoundException("Activity", activity.getId());
        }
        return activity;
    }

    private void requireActiveCategory(UUID categoryId) {
        Category category = categories.findById(categoryId)
                .orElseThrow(() -> new ResourceNotFoundException("Category", categoryId));
        if (!category.isActive()) {
            throw new tn.exploretunisia.catalog.activity.domain.ActivityDomainException(
                    "category is not active: " + categoryId);
        }
    }

    private void requireActiveDestination(UUID destinationId) {
        var destination = destinations.findById(destinationId)
                .orElseThrow(() -> new ResourceNotFoundException("Destination", destinationId));
        if (!destination.isActive()) {
            throw new tn.exploretunisia.catalog.activity.domain.ActivityDomainException(
                    "destination is not active: " + destinationId);
        }
    }

    private ActivityDetailResponse detail(Activity activity, boolean includeInternal) {
        List<ActivityMediaResponse> mediaResponses = media.findByActivityIdOrderBySortOrderAsc(activity.getId())
                .stream().filter(item -> includeInternal || item.getVisibility() == MediaVisibility.PUBLIC)
                .map(ActivityMediaResponse::from).toList();
        List<ActivityStatusHistoryResponse> statusHistory = includeInternal
                ? history.findByActivityIdOrderByChangedAtAsc(activity.getId())
                .stream().map(ActivityStatusHistoryResponse::from).toList()
                : null;
        String providerName = providers.findById(activity.getProviderId())
                .map(ProviderCopy::getBusinessName).orElse(null);
        return ActivityDetailResponse.from(activity, providerName, mediaResponses, statusHistory);
    }

    private void recordHistory(Activity activity, ActivityStatus from, ActivityStatus to, String actor, String reason) {
        history.save(ActivityStatusHistory.record(activity.getId(), from, to, actor, reason, now()));
    }

    private Instant now() {
        return Instant.now(clock);
    }

    private String currentCorrelationId() {
        return MDC.get(CorrelationIdFilter.MDC_KEY);
    }
}
