package tn.exploretunisia.catalog.activity.application;

import org.slf4j.MDC;
import org.springframework.stereotype.Component;
import tn.exploretunisia.catalog.activity.adapter.out.persistence.ActivityRepository;
import tn.exploretunisia.catalog.activity.adapter.out.persistence.ActivityRevisionRepository;
import tn.exploretunisia.catalog.activity.domain.Activity;
import tn.exploretunisia.catalog.activity.domain.ActivityContent;
import tn.exploretunisia.catalog.activity.domain.PickupPlace;
import tn.exploretunisia.commons.event.EventEnvelope;
import tn.exploretunisia.commons.outbox.OutboxRecorder;
import tn.exploretunisia.commons.web.CorrelationIdFilter;

import java.util.List;
import java.util.UUID;

/**
 * All events of an activity, in order, on one topic. Each carries the whole public state, never a draft. Only a rejection is
 * different: it changes nothing public, so it has just the title, for the message to the provider.
 */
@Component
class ActivityEvents {

    static final String TOPIC = "catalog.activity.v1";
    private static final String AGGREGATE_TYPE = "Activity";

    record State(UUID activityId, UUID providerId, String status, String title, UUID categoryId, UUID destinationId,
                 int durationMinutes, int minParticipants, int maxParticipants, long priceAmount,
                 String priceCurrency, String cancellationPolicy, int nights, Integer bookingNoticeHours,
                 List<PickupPlace> pickup) {
    }

    record Rejected(UUID activityId, UUID providerId, String title) {
    }

    private final ActivityRepository activities;
    private final ActivityRevisionRepository revisions;
    private final OutboxRecorder outbox;

    ActivityEvents(ActivityRepository activities, ActivityRevisionRepository revisions, OutboxRecorder outbox) {
        this.activities = activities;
        this.revisions = revisions;
        this.outbox = outbox;
    }

    /** @param title of the version that was refused */
    void rejected(Activity changed, String title) {
        Activity activity = activities.saveAndFlush(changed);
        record("activity.rejected.v1", activity, new Rejected(activity.getId(), activity.getProviderId(), title));
    }

    void publish(String eventType, Activity changed) {
        // Written first, because writing is what raises the version.
        Activity activity = activities.saveAndFlush(changed);
        ActivityContent live = revisions.findById(activity.getLiveRevisionId()).orElseThrow().getContent();
        record(eventType, activity,
                new State(activity.getId(), activity.getProviderId(), activity.getStatus().name(), activity.getTitle(),
                        activity.getCategoryId(), activity.getDestinationId(), activity.getDurationMinutes(),
                        activity.getMinParticipants(), activity.getMaxParticipants(), activity.getPriceAmount(),
                        activity.getPriceCurrency(), activity.getCancellationPolicyCode(), activity.getNights(),
                        live.bookingNoticeHours(), live.pickup()));
    }

    private void record(String eventType, Activity activity, Object payload) {
        String id = activity.getId().toString();
        outbox.record(TOPIC, AGGREGATE_TYPE, id, EventEnvelope.of(eventType, 1, id, activity.getVersion(),
                MDC.get(CorrelationIdFilter.MDC_KEY), payload));
    }
}
