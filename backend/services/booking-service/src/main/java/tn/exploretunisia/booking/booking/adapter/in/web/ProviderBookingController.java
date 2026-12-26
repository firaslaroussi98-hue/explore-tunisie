package tn.exploretunisia.booking.booking.adapter.in.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tn.exploretunisia.booking.booking.adapter.in.web.dto.ProviderBookingResponse;
import tn.exploretunisia.booking.booking.application.BookingService;
import tn.exploretunisia.commons.security.CurrentPrincipal;
import tn.exploretunisia.commons.web.PageResponse;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/provider/bookings")
@Tag(name = "Bookings (provider)")
public class ProviderBookingController {

    private static final int MAX_PAGE_SIZE = 100;

    private final BookingService bookingService;
    private final CurrentPrincipal currentPrincipal;

    public ProviderBookingController(BookingService bookingService, CurrentPrincipal currentPrincipal) {
        this.bookingService = bookingService;
        this.currentPrincipal = currentPrincipal;
    }

    @GetMapping
    @Operation(summary = "List bookings for the authenticated provider")
    public PageResponse<ProviderBookingResponse> list(@RequestParam(defaultValue = "0") int page,
                                              @RequestParam(defaultValue = "20") int size) {
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE));
        return bookingService.listForProvider(currentPrincipal.providerId(), pageable);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get a booking belonging to the authenticated provider")
    public ProviderBookingResponse get(@PathVariable UUID id) {
        return bookingService.getForProvider(id, currentPrincipal.providerId());
    }

    @PostMapping("/{id}/completion")
    @Operation(summary = "Mark a confirmed booking as completed after the activity took place")
    public ProviderBookingResponse complete(@PathVariable UUID id) {
        return bookingService.markCompleted(id, currentPrincipal.providerId());
    }

    @PostMapping("/{id}/no-show")
    @Operation(summary = "Say that the travelers of a confirmed booking did not come")
    public ProviderBookingResponse noShow(@PathVariable UUID id) {
        return bookingService.markNoShow(id, currentPrincipal.providerId());
    }
}
