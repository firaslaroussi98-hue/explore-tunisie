package tn.exploretunisia.booking.schedule.adapter.in.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import tn.exploretunisia.booking.booking.adapter.in.web.dto.ProviderBookingResponse;
import tn.exploretunisia.booking.booking.application.BookingService;
import tn.exploretunisia.booking.schedule.adapter.in.web.dto.CapacityRequest;
import tn.exploretunisia.booking.schedule.adapter.in.web.dto.CreateScheduleRequest;
import tn.exploretunisia.booking.schedule.adapter.in.web.dto.ProviderScheduleResponse;
import tn.exploretunisia.booking.schedule.adapter.in.web.dto.SessionCancellationRequest;
import tn.exploretunisia.booking.schedule.application.ScheduleService;
import tn.exploretunisia.commons.security.CurrentPrincipal;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/provider")
@Tag(name = "Sessions (provider)")
public class ProviderScheduleController {

    private static final int MAX_DAYS = 62;

    private final ScheduleService schedules;
    private final BookingService bookings;
    private final CurrentPrincipal currentPrincipal;

    public ProviderScheduleController(ScheduleService schedules, BookingService bookings,
                                      CurrentPrincipal currentPrincipal) {
        this.schedules = schedules;
        this.bookings = bookings;
        this.currentPrincipal = currentPrincipal;
    }

    @PostMapping("/activities/{activityId}/schedules")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Open one session of a published activity, or the same one every week")
    public List<ProviderScheduleResponse> create(@PathVariable UUID activityId,
                                                 @Valid @RequestBody CreateScheduleRequest request) {
        requireNear(request.startAt().toLocalDate());
        return schedules.create(currentPrincipal.providerId(), activityId, request);
    }

    @GetMapping("/schedules")
    @Operation(summary = "The provider's sessions from one day to another, both included, at most 62 days")
    public List<ProviderScheduleResponse> list(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                               @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        requireNear(from);
        if (to.isBefore(from) || to.isAfter(from.plusDays(MAX_DAYS))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Ask for at most " + MAX_DAYS + " days");
        }
        return schedules.listForProvider(currentPrincipal.providerId(), from, to);
    }

    @GetMapping("/schedules/{id}")
    @Operation(summary = "One of the provider's sessions")
    public ProviderScheduleResponse get(@PathVariable UUID id) {
        return schedules.get(currentPrincipal.providerId(), id);
    }

    @GetMapping("/schedules/{id}/bookings")
    @Operation(summary = "All bookings of a session")
    public List<ProviderBookingResponse> bookings(@PathVariable UUID id) {
        return bookings.listOfSession(id, currentPrincipal.providerId());
    }

    @PutMapping("/schedules/{id}/capacity")
    @Operation(summary = "Change the number of places, never below those already taken")
    public ProviderScheduleResponse changeCapacity(@PathVariable UUID id, @Valid @RequestBody CapacityRequest request) {
        return schedules.changeCapacity(currentPrincipal.providerId(), id, request.capacity());
    }

    @PostMapping("/schedules/{id}/closing")
    @Operation(summary = "Take no new bookings; the existing ones stay")
    public ProviderScheduleResponse close(@PathVariable UUID id) {
        return schedules.close(currentPrincipal.providerId(), id);
    }

    @PostMapping("/schedules/{id}/reopening")
    @Operation(summary = "Take bookings again")
    public ProviderScheduleResponse reopen(@PathVariable UUID id) {
        return schedules.reopen(currentPrincipal.providerId(), id);
    }

    @PostMapping("/schedules/{id}/cancellation")
    @Operation(summary = "Cancel a session, until its end. Everyone who paid gets everything back and reads the reason.")
    public ProviderScheduleResponse cancel(@PathVariable UUID id, @Valid @RequestBody SessionCancellationRequest request) {
        bookings.cancelSession(id, currentPrincipal.providerId(), request.reason().strip());
        return schedules.get(currentPrincipal.providerId(), id);
    }

    /** Far beyond any plan, but still something a database can store. */
    private static void requireNear(LocalDate day) {
        if (day.getYear() < 2000 || day.getYear() > 2100) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The date must be between 2000 and 2100");
        }
    }
}
