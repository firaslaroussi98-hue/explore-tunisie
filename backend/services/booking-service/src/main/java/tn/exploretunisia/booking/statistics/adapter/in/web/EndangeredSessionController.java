package tn.exploretunisia.booking.statistics.adapter.in.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tn.exploretunisia.booking.statistics.adapter.out.persistence.BookingFigures;
import tn.exploretunisia.commons.web.PageResponse;

@RestController
@RequestMapping("/api/v1/admin/schedules")
@Tag(name = "Bookings (support)")
public class EndangeredSessionController {

    private final BookingFigures figures;

    public EndangeredSessionController(BookingFigures figures) {
        this.figures = figures;
    }

    @GetMapping("/suspended")
    @Operation(summary = "Dates people paid for whose activity or provider is suspended, the nearest first")
    public PageResponse<BookingFigures.Endangered> list(@RequestParam(defaultValue = "0") @Min(0) @Max(100_000) int page,
                                                        @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return PageResponse.of(figures.endangered(size, (long) page * size), page, size, figures.countEndangered());
    }
}
