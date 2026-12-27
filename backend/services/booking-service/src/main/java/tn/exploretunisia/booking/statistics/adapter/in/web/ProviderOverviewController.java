package tn.exploretunisia.booking.statistics.adapter.in.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tn.exploretunisia.booking.schedule.adapter.in.web.dto.ProviderScheduleResponse;
import tn.exploretunisia.booking.schedule.application.ScheduleService;
import tn.exploretunisia.booking.statistics.adapter.out.persistence.BookingFigures;
import tn.exploretunisia.commons.security.CurrentPrincipal;
import tn.exploretunisia.commons.web.MonthRange;

import java.time.YearMonth;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/provider/bookings")
@Tag(name = "Overview (provider)")
public class ProviderOverviewController {

    /**
     * @param next       sessions that are not over, the nearest first
     * @param attendance sessions that are over and whose travelers must still be marked, the oldest first
     */
    public record OverviewResponse(List<ProviderScheduleResponse> next, List<BookingFigures.Unmarked> attendance) {
    }

    public record BookingMonthsResponse(List<BookingFigures.Month> months) {
    }

    private static final int NEXT = 5;
    private static final int UNMARKED = 20;

    private final BookingFigures figures;
    private final ScheduleService schedules;
    private final CurrentPrincipal principal;

    public ProviderOverviewController(BookingFigures figures, ScheduleService schedules, CurrentPrincipal principal) {
        this.figures = figures;
        this.schedules = schedules;
        this.principal = principal;
    }

    @GetMapping("/overview")
    @Operation(summary = "The next sessions, and those whose attendance must still be marked")
    public OverviewResponse overview() {
        UUID provider = principal.providerId();
        return new OverviewResponse(schedules.next(provider, NEXT), figures.unmarked(provider, UNMARKED));
    }

    @GetMapping("/months")
    @Operation(summary = "Bookings by the month of the outing. At most 24 months; empty ones are left out.")
    public BookingMonthsResponse months(@RequestParam YearMonth from, @RequestParam YearMonth to) {
        return new BookingMonthsResponse(figures.months(principal.providerId(), new MonthRange(from, to)));
    }
}
