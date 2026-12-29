package tn.exploretunisia.booking.booking.adapter.in.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tn.exploretunisia.booking.booking.adapter.in.web.dto.BookingResponse;
import tn.exploretunisia.booking.booking.adapter.in.web.dto.CancellationRequest;
import tn.exploretunisia.booking.booking.adapter.in.web.dto.CreateBookingRequest;
import tn.exploretunisia.booking.booking.adapter.in.web.dto.PickupRequest;
import tn.exploretunisia.booking.booking.application.BookingService;
import tn.exploretunisia.commons.security.CurrentPrincipal;
import tn.exploretunisia.commons.web.PageResponse;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Bookings (customer)")
public class BookingController {

    private static final int MAX_PAGE_SIZE = 100;

    private final BookingService bookingService;
    private final CurrentPrincipal currentPrincipal;

    public BookingController(BookingService bookingService, CurrentPrincipal currentPrincipal) {
        this.bookingService = bookingService;
        this.currentPrincipal = currentPrincipal;
    }

    @PostMapping("/bookings")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Take places and hold them for 15 minutes until payment. "
            + "A repeated request with the same Idempotency-Key returns the first booking.")
    public BookingResponse create(@Valid @RequestBody CreateBookingRequest request,
                                  @RequestHeader("Idempotency-Key") @NotBlank @Size(max = 100) String idempotencyKey) {
        return bookingService.create(currentPrincipal.userId(), request, idempotencyKey);
    }

    @GetMapping("/bookings/{id}")
    @Operation(summary = "Get one of the current customer's bookings")
    public BookingResponse get(@PathVariable UUID id) {
        return bookingService.getForCustomer(id, currentPrincipal.userId());
    }

    @GetMapping("/me/bookings")
    @Operation(summary = "List the current customer's bookings")
    public PageResponse<BookingResponse> listMine(@RequestParam(defaultValue = "0") int page,
                                                  @RequestParam(defaultValue = "20") int size) {
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE));
        return bookingService.listMine(currentPrincipal.userId(), pageable);
    }

    @PutMapping("/bookings/{id}/pickup")
    @Operation(summary = "Choose or change where I am fetched, until booking closes")
    public BookingResponse changePickup(@PathVariable UUID id, @Valid @RequestBody PickupRequest request) {
        return bookingService.changePickup(id, currentPrincipal.userId(), request.toPickup());
    }

    @DeleteMapping("/bookings/{id}/pickup")
    @Operation(summary = "Come to the meeting point instead, until booking closes")
    public BookingResponse removePickup(@PathVariable UUID id) {
        return bookingService.changePickup(id, currentPrincipal.userId(), null);
    }

    @PostMapping("/bookings/{id}/cancellation-requests")
    @Operation(summary = "Give up a booking. For a paid one, repeat the refund that was shown: another amount answers 409.")
    public BookingResponse cancel(@PathVariable UUID id,
                                  @Valid @RequestBody(required = false) CancellationRequest request) {
        return bookingService.requestCancellation(id, currentPrincipal.userId(),
                request == null ? null : request.refundAmount(), request == null ? null : request.reason());
    }
}
