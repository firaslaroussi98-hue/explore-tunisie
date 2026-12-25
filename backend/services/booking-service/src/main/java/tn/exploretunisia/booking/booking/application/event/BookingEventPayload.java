package tn.exploretunisia.booking.booking.application.event;

import com.fasterxml.jackson.annotation.JsonInclude;
import tn.exploretunisia.booking.booking.domain.Booking;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Payload used by booking lifecycle events. Deliberately excludes participant personal
 * data; consumers that need it must call the booking API with proper authorization.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record BookingEventPayload(
        UUID bookingId,
        UUID scheduleId,
        UUID activityId,
        UUID providerId,
        UUID customerId,
        String status,
        int participantsCount,
        BigDecimal totalAmount,
        String currency,
        Instant holdExpiresAt,
        String reason
) {

    public static BookingEventPayload of(Booking booking, String reason) {
        return new BookingEventPayload(booking.getId(), booking.getScheduleId(), booking.getActivityId(),
                booking.getProviderId(), booking.getCustomerId(), booking.getStatus().name(),
                booking.getParticipantsCount(), booking.getTotalAmount(), booking.getTotalCurrency(),
                booking.getHoldExpiresAt(), reason);
    }
}
