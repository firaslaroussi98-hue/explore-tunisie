package tn.exploretunisia.booking.schedule.adapter.in.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import org.springframework.format.annotation.DateTimeFormat;
import tn.exploretunisia.booking.schedule.adapter.in.web.dto.ScheduleResponse;
import tn.exploretunisia.booking.schedule.application.ScheduleService;

import java.time.LocalDate;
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
    @Operation(summary = "Sessions of an activity that can still be booked")
    public List<ScheduleResponse> list(@PathVariable UUID activityId,
                                       @Parameter(description = "First day, in Tunisia. At most 200 sessions are returned.")
                                       @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from) {
        if (from != null && (from.getYear() < 2000 || from.getYear() > 2100)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The date must be between 2000 and 2100");
        }
        return scheduleService.listBookable(activityId, from);
    }

    @GetMapping("/{id}")
    @Operation(summary = "One session, while it can still be booked")
    public ScheduleResponse get(@PathVariable UUID activityId, @PathVariable UUID id) {
        return scheduleService.getBookable(activityId, id);
    }
}
