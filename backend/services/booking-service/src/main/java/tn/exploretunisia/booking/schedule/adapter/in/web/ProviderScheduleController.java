package tn.exploretunisia.booking.schedule.adapter.in.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tn.exploretunisia.booking.schedule.adapter.in.web.dto.CreateScheduleRequest;
import tn.exploretunisia.booking.schedule.adapter.in.web.dto.ScheduleResponse;
import tn.exploretunisia.booking.schedule.application.ScheduleService;
import tn.exploretunisia.booking.shared.security.CurrentPrincipal;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/provider/activities/{activityId}/schedules")
@Tag(name = "Schedules (provider)")
public class ProviderScheduleController {

    private final ScheduleService scheduleService;
    private final CurrentPrincipal currentPrincipal;

    public ProviderScheduleController(ScheduleService scheduleService, CurrentPrincipal currentPrincipal) {
        this.scheduleService = scheduleService;
        this.currentPrincipal = currentPrincipal;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create a schedule (capacity + price) for one of the provider's published activities")
    public ScheduleResponse create(@PathVariable UUID activityId,
                                   @Valid @RequestBody CreateScheduleRequest request) {
        return scheduleService.createSchedule(currentPrincipal.providerId(), activityId, request);
    }
}
