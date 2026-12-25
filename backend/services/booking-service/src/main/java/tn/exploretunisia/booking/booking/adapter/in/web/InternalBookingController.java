package tn.exploretunisia.booking.booking.adapter.in.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tn.exploretunisia.booking.booking.adapter.in.web.dto.BookingResponse;
import tn.exploretunisia.booking.booking.application.BookingService;

import java.util.UUID;

/**
 * Service-to-service endpoints. In production these require the {@code SERVICE} role,
 * i.e. a client-credentials token; they are the boundary the payment service will call
 * once a payment is verified. Never expose these to end users.
 */
@RestController
@RequestMapping("/api/v1/internal/bookings")
@Tag(name = "Bookings (internal)")
public class InternalBookingController {

    private final BookingService bookingService;

    public InternalBookingController(BookingService bookingService) {
        this.bookingService = bookingService;
    }

    @PostMapping("/{id}/confirm")
    @Operation(summary = "Confirm a booking after verified payment (called by the payment service)")
    public BookingResponse confirm(@PathVariable UUID id) {
        return bookingService.confirm(id, "payment confirmed");
    }
}
