package tn.exploretunisia.booking.schedule.adapter.in.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tn.exploretunisia.booking.schedule.adapter.in.web.dto.ScheduleResponse;
import tn.exploretunisia.booking.schedule.application.ScheduleService;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/activities/{activityId}/schedules")
@Tag(name = "Schedules (public)")
public class ScheduleController {

    private final ScheduleService scheduleService;

    public ScheduleController(ScheduleService scheduleService) {
        this.scheduleService = scheduleService;
    }

    @GetMapping
    @Operation(summary = "List upcoming open schedules with remaining capacity for an activity")
    public List<ScheduleResponse> list(@PathVariable UUID activityId) {
        return scheduleService.listOpenUpcoming(activityId);
    }
}
