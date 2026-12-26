package tn.exploretunisia.booking.schedule.application;

import org.slf4j.MDC;
import org.springframework.stereotype.Component;
import tn.exploretunisia.booking.schedule.adapter.out.persistence.ActivityScheduleRepository;
import tn.exploretunisia.booking.schedule.domain.ActivitySchedule;
import tn.exploretunisia.commons.event.EventEnvelope;
import tn.exploretunisia.commons.outbox.OutboxRecorder;
import tn.exploretunisia.commons.web.CorrelationIdFilter;

import java.time.Instant;
import java.util.UUID;

/**
 * Tells other services how many places a session still has. Each event carries the whole state and nothing
 * about the people who booked. Copies are for searching only: a booking always asks this service.
 */
@Component
public class SessionEvents {

    static final String TOPIC = "booking.availability.v1";
    private static final String TYPE = "availability.changed.v1";

    record State(UUID sessionId, UUID activityId, UUID providerId, Instant startAt, Instant endAt,
                 Instant bookingClosesAt, String status, int capacity, int remaining) {
    }

    private final ActivityScheduleRepository schedules;
    private final OutboxRecorder outbox;

    public SessionEvents(ActivityScheduleRepository schedules, OutboxRecorder outbox) {
        this.schedules = schedules;
        this.outbox = outbox;
    }

    /** Call it after the change, in the same transaction: the row is still locked, so events stay in order. */
    public void changed(UUID sessionId) {
        ActivitySchedule session = schedules.findById(sessionId).orElseThrow();
        String id = sessionId.toString();
        outbox.record(TOPIC, "Session", id, EventEnvelope.of(TYPE, 1, id, session.getVersion(),
                MDC.get(CorrelationIdFilter.MDC_KEY),
                new State(sessionId, session.getActivityId(), session.getProviderId(), session.getStartAt(),
                        session.getEndAt(), session.getBookingClosesAt(), session.getStatus().name(),
                        session.getCapacity(), session.remainingCapacity())));
    }
}
