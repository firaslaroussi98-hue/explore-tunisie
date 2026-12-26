package tn.exploretunisia.booking.booking.adapter.in.web.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import tn.exploretunisia.booking.booking.domain.Booking;
import tn.exploretunisia.booking.booking.domain.BookingStatus;

import java.time.Instant;
import java.util.UUID;

/** What the traveler sees of their own booking. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record BookingResponse(
        UUID id,
        UUID activityId,
        UUID providerId,
        String activityTitle,
        BookingStatus status,
        Instant sessionStartAt,
        Instant sessionEndAt,
        int adults,
        int children,
        int participantsCount,
        String contactName,
        String contactPhone,
        long unitPriceAmount,
        String unitPriceCurrency,
        long totalAmount,
        String totalCurrency,
        String cancellationPolicy,
        Instant holdExpiresAt,
        Instant createdAt
) {

    public static BookingResponse of(Booking b) {
        return new BookingResponse(b.getId(), b.getActivityId(), b.getProviderId(), b.getActivityTitle(), b.getStatus(),
                b.getSessionStartAt(), b.getSessionEndAt(), b.getTravelers().adults(), b.getTravelers().children(),
                b.getParticipantsCount(), b.getTravelers().contactName(), b.getTravelers().contactPhone(),
                b.getUnitPriceAmount(), b.getUnitPriceCurrency(), b.getTotalAmount(), b.getTotalCurrency(),
                b.getCancellationPolicy(), b.getHoldExpiresAt(), b.getCreatedAt());
    }
}
