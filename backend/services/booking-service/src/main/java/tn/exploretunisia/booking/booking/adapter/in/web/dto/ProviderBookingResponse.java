package tn.exploretunisia.booking.booking.adapter.in.web.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import tn.exploretunisia.booking.booking.domain.Booking;
import tn.exploretunisia.booking.booking.domain.BookingStatus;

import java.time.Instant;
import java.util.UUID;

/** What the provider sees. Who booked appears only once it is paid, and until they close the account. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ProviderBookingResponse(
        UUID id,
        UUID scheduleId,
        UUID activityId,
        String activityTitle,
        BookingStatus status,
        Instant sessionStartAt,
        Instant sessionEndAt,
        int adults,
        int children,
        int participantsCount,
        @Schema(description = "Only for a paid booking of an open account") String contactName,
        @Schema(description = "Only for a paid booking of an open account") String contactPhone,
        @Schema(description = "Only for a paid booking of an open account. Empty when they come to the meeting point") PickupResponse pickup,
        long totalAmount,
        String totalCurrency,
        Instant createdAt
) {

    public static ProviderBookingResponse of(Booking b, boolean customerLeft) {
        boolean named = b.getStatus().isPaid() && !customerLeft;
        return new ProviderBookingResponse(b.getId(), b.getScheduleId(), b.getActivityId(), b.getActivityTitle(),
                b.getStatus(), b.getSessionStartAt(), b.getSessionEndAt(), b.getTravelers().adults(),
                b.getTravelers().children(), b.getParticipantsCount(), named ? b.getTravelers().contactName() : null,
                named ? b.getTravelers().contactPhone() : null, named ? PickupResponse.of(b) : null, b.getTotalAmount(), b.getTotalCurrency(), b.getCreatedAt());
    }
}
