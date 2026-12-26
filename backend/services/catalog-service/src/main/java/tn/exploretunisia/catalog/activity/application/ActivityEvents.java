package tn.exploretunisia.catalog.activity.application;

import org.slf4j.MDC;
import org.springframework.stereotype.Component;
import tn.exploretunisia.catalog.activity.adapter.out.persistence.ActivityRepository;
import tn.exploretunisia.catalog.activity.domain.Activity;
import tn.exploretunisia.commons.event.EventEnvelope;
import tn.exploretunisia.commons.outbox.OutboxRecorder;
import tn.exploretunisia.commons.web.CorrelationIdFilter;

import java.util.UUID;

/** All events of an activity, in order, on one topic. Each carries the whole public state, never a draft. */
@Component
class ActivityEvents {

    static final String TOPIC = "catalog.activity.v1";
    private static final String AGGREGATE_TYPE = "Activity";

    record State(UUID activityId, UUID providerId, String status, String title, UUID categoryId, UUID destinationId,
                 int durationMinutes, int minParticipants, int maxParticipants, long priceAmount,
                 String priceCurrency, String cancellationPolicy) {
    }

    private final ActivityRepository activities;
    private final OutboxRecorder outbox;

    ActivityEvents(ActivityRepository activities, OutboxRecorder outbox) {
        this.activities = activities;
        this.outbox = outbox;
    }

    void publish(String eventType, Activity changed) {
        // Written first, because writing is what raises the version.
        Activity activity = activities.saveAndFlush(changed);
        String id = activity.getId().toString();
        outbox.record(TOPIC, AGGREGATE_TYPE, id, EventEnvelope.of(eventType, 1, id, activity.getVersion(),
                MDC.get(CorrelationIdFilter.MDC_KEY),
                new State(activity.getId(), activity.getProviderId(), activity.getStatus().name(), activity.getTitle(),
                        activity.getCategoryId(), activity.getDestinationId(), activity.getDurationMinutes(),
                        activity.getMinParticipants(), activity.getMaxParticipants(), activity.getPriceAmount(),
                        activity.getPriceCurrency(), activity.getCancellationPolicyCode())));
    }
}
