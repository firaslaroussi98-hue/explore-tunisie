package tn.exploretunisia.booking.booking.adapter.in.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tn.exploretunisia.booking.booking.adapter.in.web.dto.SupportBookingResponse;
import tn.exploretunisia.booking.booking.adapter.in.web.dto.SupportCancellationRequest;
import tn.exploretunisia.booking.booking.application.BookingService;
import tn.exploretunisia.booking.schedule.adapter.in.web.dto.SessionCancellationRequest;

import java.util.UUID;

/** Support staff help when the traveler or the provider cannot cancel. Everything done here is in the audit log. */
@RestController
@RequestMapping("/api/v1/admin")
@Tag(name = "Bookings (support)")
public class SupportController {

    private final BookingService bookings;

    public SupportController(BookingService bookings) {
        this.bookings = bookings;
    }

    @GetMapping("/bookings/{id}")
    @Operation(summary = "One booking by its number, without who made it")
    public SupportBookingResponse get(@PathVariable UUID id) {
        return bookings.getForSupport(id);
    }

    @PostMapping("/bookings/{id}/cancellation")
    @Operation(summary = "Cancel a booking, with the refund of its rule or a full one")
    public SupportBookingResponse cancel(@PathVariable UUID id, @Valid @RequestBody SupportCancellationRequest request) {
        return bookings.cancelBySupport(id, request.refund(), request.refundAmount(), request.reason().strip());
    }

    @PostMapping("/schedules/{id}/cancellation")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Cancel a session for the provider. Everyone who paid gets everything back.")
    public void cancelSession(@PathVariable UUID id, @Valid @RequestBody SessionCancellationRequest request) {
        bookings.cancelSessionBySupport(id, request.reason().strip());
    }
}
