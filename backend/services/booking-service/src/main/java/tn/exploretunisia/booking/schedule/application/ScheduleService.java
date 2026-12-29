package tn.exploretunisia.booking.schedule.application;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.exploretunisia.booking.activity.adapter.out.persistence.ActivityCopies;
import tn.exploretunisia.booking.activity.domain.ActivityCopy;
import tn.exploretunisia.booking.activity.domain.ActivityNotAvailableException;
import tn.exploretunisia.booking.schedule.adapter.in.web.dto.CreateScheduleRequest;
import tn.exploretunisia.booking.schedule.adapter.in.web.dto.ProviderScheduleResponse;
import tn.exploretunisia.booking.schedule.adapter.in.web.dto.ScheduleResponse;
import tn.exploretunisia.booking.schedule.adapter.out.persistence.ActivityScheduleRepository;
import tn.exploretunisia.booking.schedule.domain.ActivitySchedule;
import tn.exploretunisia.booking.schedule.domain.ScheduleDomainException;
import tn.exploretunisia.booking.schedule.domain.ScheduleStatus;
import tn.exploretunisia.commons.error.ResourceNotFoundException;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Sessions of an activity: when it takes place, how many places it has and what it costs. */
@Service
public class ScheduleService {

    public static final ZoneId TUNISIA = ZoneId.of("Africa/Tunis");

    private final ActivityScheduleRepository schedules;
    private final ActivityCopies activities;
    private final SessionEvents events;
    private final Clock clock;
    private final Duration closesBefore;

    public ScheduleService(ActivityScheduleRepository schedules, ActivityCopies activities, SessionEvents events,
                           Clock clock, @Value("${etx.booking.closes-before-start:PT12H}") Duration closesBefore) {
        this.schedules = schedules;
        this.activities = activities;
        this.events = events;
        this.clock = clock;
        this.closesBefore = closesBefore;
    }

    /** One session, or the same one every week. Either all of them are created or none. */
    @Transactional
    public List<ProviderScheduleResponse> create(UUID providerId, UUID activityId, CreateScheduleRequest request) {
        ActivityCopy activity = activities.find(activityId).filter(one -> one.providerId().equals(providerId))
                .orElseThrow(() -> new ResourceNotFoundException("Activity", activityId));
        if (!activity.isBookable(Duration.ofMinutes(activity.durationMinutes()))) {
            throw new ActivityNotAvailableException(activityId);
        }
        schedules.lockActivity(activityId);
        Instant now = Instant.now(clock);
        List<ProviderScheduleResponse> created = new ArrayList<>();
        for (int week = 0; week <= request.repeatWeeks(); week++) {
            Instant startAt = request.startAt().plusWeeks(week).atZone(TUNISIA).toInstant();
            if (schedules.existsByActivityIdAndStartAtAndStatusNot(activityId, startAt, ScheduleStatus.CANCELLED)) {
                throw ScheduleDomainException.exists(startAt);
            }
            ActivitySchedule session = schedules.saveAndFlush(ActivitySchedule.open(activity, startAt,
                    startAt.minus(activity.closesBefore(closesBefore)), request.capacity(), request.priceAmount(), now));
            events.changed(session.getId());
            created.add(ProviderScheduleResponse.of(session, activity));
        }
        return created;
    }

    @Transactional(readOnly = true)
    public List<ScheduleResponse> listBookable(UUID activityId, LocalDate from) {
        Optional<ActivityCopy> activity = activities.find(activityId);
        return activity.isEmpty() ? List.of() : schedules.findBookable(activityId,
                from == null ? Instant.EPOCH : from.atStartOfDay(TUNISIA).toInstant(), Instant.now(clock)).stream()
                .filter(session -> activity.get().isBookable(session.length()))
                .map(session -> ScheduleResponse.of(session, activity.get())).toList();
    }

    @Transactional(readOnly = true)
    public ScheduleResponse getBookable(UUID activityId, UUID scheduleId) {
        return activities.find(activityId)
                .flatMap(activity -> schedules.findById(scheduleId)
                        .filter(session -> session.getActivityId().equals(activityId) && session.acceptsBookings(Instant.now(clock))
                                && activity.isBookable(session.length()))
                        .map(session -> ScheduleResponse.of(session, activity)))
                .orElseThrow(() -> new ResourceNotFoundException("Schedule", scheduleId));
    }

    /** @param to the last day, included */
    @Transactional(readOnly = true)
    public List<ProviderScheduleResponse> listForProvider(UUID providerId, LocalDate from, LocalDate to) {
        return show(schedules.findForProvider(providerId,
                from.atStartOfDay(TUNISIA).toInstant(), to.plusDays(1).atStartOfDay(TUNISIA).toInstant()));
    }

    /** What is not over yet, the nearest first. */
    @Transactional(readOnly = true)
    public List<ProviderScheduleResponse> next(UUID providerId, int limit) {
        return show(schedules.findNext(providerId, Instant.now(clock), Limit.of(limit)));
    }

    private List<ProviderScheduleResponse> show(List<ActivitySchedule> sessions) {
        Map<UUID, ActivityCopy> copies = activities
                .findAll(sessions.stream().map(ActivitySchedule::getActivityId).distinct().toList()).stream()
                .collect(Collectors.toMap(ActivityCopy::activityId, Function.identity()));
        return sessions.stream().filter(session -> copies.containsKey(session.getActivityId()))
                .map(session -> ProviderScheduleResponse.of(session, copies.get(session.getActivityId()))).toList();
    }

    @Transactional(readOnly = true)
    public ProviderScheduleResponse get(UUID providerId, UUID sessionId) {
        return show(schedules.findById(sessionId).filter(session -> session.belongsTo(providerId))
                .orElseThrow(() -> new ResourceNotFoundException("Schedule", sessionId)));
    }

    @Transactional
    public ProviderScheduleResponse changeCapacity(UUID providerId, UUID sessionId, int capacity) {
        return change(providerId, sessionId,
                session -> session.changeCapacity(capacity, activityOf(session), Instant.now(clock)));
    }

    /** No new bookings; the ones that exist stay. */
    @Transactional
    public ProviderScheduleResponse close(UUID providerId, UUID sessionId) {
        return change(providerId, sessionId, session -> session.close(Instant.now(clock)));
    }

    @Transactional
    public ProviderScheduleResponse reopen(UUID providerId, UUID sessionId) {
        return change(providerId, sessionId, session -> session.reopen(Instant.now(clock)));
    }

    private ProviderScheduleResponse change(UUID providerId, UUID sessionId, Consumer<ActivitySchedule> change) {
        ActivitySchedule session = schedules.lock(sessionId).filter(one -> one.belongsTo(providerId))
                .orElseThrow(() -> new ResourceNotFoundException("Schedule", sessionId));
        change.accept(session);
        schedules.saveAndFlush(session);
        events.changed(sessionId);
        return show(session);
    }

    private ProviderScheduleResponse show(ActivitySchedule session) {
        return ProviderScheduleResponse.of(session, activityOf(session));
    }

    private ActivityCopy activityOf(ActivitySchedule session) {
        return activities.find(session.getActivityId())
                .orElseThrow(() -> new ResourceNotFoundException("Activity", session.getActivityId()));
    }
}
