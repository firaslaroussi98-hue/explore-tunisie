package tn.exploretunisia.booking.schedule.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionOperations;
import tn.exploretunisia.commons.error.ResourceNotFoundException;
import tn.exploretunisia.booking.integration.catalog.ActivitySnapshot;
import tn.exploretunisia.booking.integration.catalog.CatalogClient;
import tn.exploretunisia.booking.schedule.adapter.in.web.dto.CreateScheduleRequest;
import tn.exploretunisia.booking.schedule.adapter.in.web.dto.ScheduleResponse;
import tn.exploretunisia.booking.schedule.adapter.out.persistence.ActivityScheduleRepository;
import tn.exploretunisia.booking.schedule.domain.ActivitySchedule;
import tn.exploretunisia.booking.schedule.domain.ScheduleDomainException;
import tn.exploretunisia.booking.schedule.domain.ScheduleStatus;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class ScheduleService {

    private final ActivityScheduleRepository schedules;
    private final CatalogClient catalogClient;
    private final SessionEvents events;
    private final TransactionOperations transaction;
    private final Clock clock;

    public ScheduleService(ActivityScheduleRepository schedules, CatalogClient catalogClient,
                           SessionEvents events, TransactionOperations transaction, Clock clock) {
        this.schedules = schedules;
        this.catalogClient = catalogClient;
        this.events = events;
        this.transaction = transaction;
        this.clock = clock;
    }

    /** The transaction starts late: no database connection is held while catalog-service answers. */
    public ScheduleResponse createSchedule(UUID providerId, UUID activityId, CreateScheduleRequest request) {
        Instant now = Instant.now(clock);
        ActivitySnapshot activity = catalogClient.fetchPublishedActivity(activityId);
        if (!activity.providerId().equals(providerId)) {
            throw new ResourceNotFoundException("Activity", activityId);
        }
        if (request.startAt().isBefore(now)) {
            throw new ScheduleDomainException("startAt must be in the future");
        }
        ActivitySchedule schedule = ActivitySchedule.open(activityId, providerId, activity.title(),
                request.startAt(), request.endAt(), request.capacity(), request.priceAmount(),
                request.priceCurrency(), now);
        transaction.executeWithoutResult(saving -> {
            schedules.saveAndFlush(schedule);
            events.changed(schedule.getId());
        });
        return ScheduleResponse.from(schedule);
    }

    @Transactional(readOnly = true)
    public List<ScheduleResponse> listOpenUpcoming(UUID activityId) {
        return schedules.findOpenUpcoming(activityId, ScheduleStatus.OPEN, Instant.now(clock)).stream()
                .map(ScheduleResponse::from)
                .toList();
    }
}
