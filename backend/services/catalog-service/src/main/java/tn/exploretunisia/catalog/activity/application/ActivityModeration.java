package tn.exploretunisia.catalog.activity.application;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.exploretunisia.catalog.activity.adapter.in.web.dto.ActivityWorkResponse;
import tn.exploretunisia.catalog.activity.adapter.in.web.dto.ActivityWorkSummary;
import tn.exploretunisia.catalog.activity.adapter.out.persistence.ActivityRepository;
import tn.exploretunisia.catalog.activity.adapter.out.persistence.ActivityRevisionRepository;
import tn.exploretunisia.catalog.activity.domain.Activity;
import tn.exploretunisia.catalog.activity.domain.ActivityAction;
import tn.exploretunisia.catalog.activity.domain.ActivityContent;
import tn.exploretunisia.catalog.activity.domain.ActivityDomainException;
import tn.exploretunisia.catalog.activity.domain.ActivityRevision;
import tn.exploretunisia.catalog.activity.domain.ActivityStatus;
import tn.exploretunisia.catalog.activity.domain.ActivityText;
import tn.exploretunisia.catalog.category.adapter.out.persistence.CategoryRepository;
import tn.exploretunisia.catalog.category.domain.Category;
import tn.exploretunisia.catalog.destination.adapter.out.persistence.DestinationRepository;
import tn.exploretunisia.catalog.destination.domain.Destination;
import tn.exploretunisia.commons.audit.AuditRecorder;
import tn.exploretunisia.commons.error.ResourceNotFoundException;
import tn.exploretunisia.commons.security.CurrentPrincipal;
import tn.exploretunisia.commons.web.PageResponse;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Decisions of the staff. Each one is in the audit log and tells the other services. */
@Service
public class ActivityModeration {

    private static final String TARGET = "Activity";

    private final ActivityRepository activities;
    private final ActivityRevisionRepository revisions;
    private final CategoryRepository categories;
    private final DestinationRepository destinations;
    private final ActivityWork work;
    private final ActivityEvents events;
    private final AuditRecorder audit;
    private final CurrentPrincipal currentPrincipal;
    private final Clock clock;

    public ActivityModeration(ActivityRepository activities, ActivityRevisionRepository revisions,
                              CategoryRepository categories, DestinationRepository destinations, ActivityWork work,
                              ActivityEvents events, AuditRecorder audit, CurrentPrincipal currentPrincipal,
                              Clock clock) {
        this.activities = activities;
        this.revisions = revisions;
        this.categories = categories;
        this.destinations = destinations;
        this.work = work;
        this.events = events;
        this.audit = audit;
        this.currentPrincipal = currentPrincipal;
        this.clock = clock;
    }

    /** @param status PENDING_REVIEW also finds changes of an activity that is already public */
    @Transactional(readOnly = true)
    public PageResponse<ActivityWorkSummary> list(ActivityStatus status, int page, int size) {
        return work.list(status == ActivityStatus.PENDING_REVIEW
                ? activities.findWaitingForReview(PageRequest.of(page, size))
                : activities.findByStatus(status, PageRequest.of(page, size, Sort.by("updatedAt").descending())));
    }

    @Transactional(readOnly = true)
    public ActivityWorkResponse get(UUID id) {
        return work.read(activities.findById(id).orElseThrow(() -> notFound(id)));
    }

    @Transactional
    public ActivityWorkResponse approve(UUID id, Long version) {
        Instant now = Instant.now(clock);
        Activity activity = lock(id);
        ActivityEditor.requireVersion(activity, version);
        ActivityStatus before = activity.getStatus();
        ActivityRevision open = requireWaiting(id);
        work.requireMayOffer(activity, open.getContent());
        open.approve(now);
        activity.publish(open, placesOf(open.getContent()), now);
        decided(activity, ActivityAction.APPROVED, before, null, now, open.getId().toString());
        events.publish(before == ActivityStatus.PUBLISHED ? "activity.updated.v1" : "activity.published.v1", activity);
        return work.show(activity);
    }

    /** What is public stays as it is. */
    @Transactional
    public ActivityWorkResponse reject(UUID id, Long version, String reason) {
        Instant now = Instant.now(clock);
        Activity activity = lock(id);
        ActivityEditor.requireVersion(activity, version);
        ActivityStatus before = activity.getStatus();
        ActivityRevision open = requireWaiting(id);
        open.reject(reason, now);
        activity.rejected(now);
        decided(activity, ActivityAction.REJECTED, before, reason, now, open.getId().toString());
        ActivityText text = open.getContent().texts().get(open.getContent().originalLanguage());
        events.rejected(activity, text == null ? null : text.title());
        return work.show(activity);
    }

    /** Without a version: taking something offline must not fail because the provider is typing. */
    @Transactional
    public ActivityWorkResponse suspend(UUID id, String reason) {
        Instant now = Instant.now(clock);
        Activity activity = lock(id);
        activity.suspend(now);
        decided(activity, ActivityAction.SUSPENDED, ActivityStatus.PUBLISHED, reason, now, null);
        events.publish("activity.suspended.v1", activity);
        return work.show(activity);
    }

    @Transactional
    public ActivityWorkResponse reinstate(UUID id) {
        Instant now = Instant.now(clock);
        Activity activity = lock(id);
        activity.reinstate(now);
        decided(activity, ActivityAction.REINSTATED, ActivityStatus.SUSPENDED, null, now, null);
        events.publish("activity.reinstated.v1", activity);
        return work.show(activity);
    }

    private List<String> placesOf(ActivityContent content) {
        Category category = categories.findById(content.categoryId()).orElseThrow();
        Destination destination = destinations.findById(content.destinationId()).orElseThrow();
        return List.of(category.getNameFr(), category.getNameAr(), category.getNameEn(),
                destination.getNameFr(), destination.getNameAr(), destination.getNameEn());
    }

    private Activity lock(UUID id) {
        Activity activity = activities.lock(id).orElseThrow(() -> notFound(id));
        if (currentPrincipal.actsFor(activity.getProviderId())) {
            throw new ActivityDomainException("OWN_ACTIVITY", "Another staff member must decide about your activity");
        }
        return activity;
    }

    private ActivityRevision requireWaiting(UUID id) {
        return revisions.findOpen(id).filter(ActivityRevision::isPending).orElseThrow(() ->
                new ActivityDomainException("ACTIVITY_NOT_WAITING", "No version of this activity waits for a decision"));
    }

    private void decided(Activity activity, ActivityAction action, ActivityStatus before, String reason, Instant now,
                         String detail) {
        work.remember(activity, action, before, currentPrincipal.subject(), reason, now);
        audit.record("ACTIVITY_" + action, TARGET, activity.getId(), detail);
    }

    private static ResourceNotFoundException notFound(UUID id) {
        return new ResourceNotFoundException("Activity", id);
    }
}
