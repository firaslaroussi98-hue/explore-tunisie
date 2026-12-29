package tn.exploretunisia.booking.booking.adapter.in.web.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import tn.exploretunisia.booking.activity.domain.PickupPlace;
import tn.exploretunisia.booking.booking.domain.Booking;
import io.swagger.v3.oas.annotations.media.Schema;
import tn.exploretunisia.booking.booking.domain.BookingCancellation;
import tn.exploretunisia.booking.booking.domain.BookingStatus;
import tn.exploretunisia.booking.booking.domain.CancelledBy;

import java.time.Instant;
import java.util.List;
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
        @Schema(description = "Empty when the traveler comes to the meeting point") PickupResponse pickup,
        @Schema(description = "Until when the pickup can be chosen or changed. Empty in a list and once it is over.") Instant pickupOpenUntil,
        @Schema(description = "What the provider offers now, to choose from while it is open. Empty with pickupOpenUntil.") List<PickupPlace> pickupPlaces,
        String cancellationPolicy,
        @Schema(description = "The rule of this booking, the earliest step first") List<CancellationStep> cancellationSteps,
        Instant holdExpiresAt,
        Instant createdAt,
        @Schema(description = "What comes back when the traveler cancels now. Only for one paid booking that has not started.") Long refundIfCancelled,
        @Schema(description = "Until when this amount is true. Empty once it is 0.") Instant refundFallsAt,
        CancelledBy cancelledBy,
        @Schema(description = "What was to be given back. Empty when nobody had paid.") Long refundAmount,
        @Schema(description = "Why the provider cancelled") String cancellationReason
) {

    /** For a list: without what depends on the moment. */
    public static BookingResponse of(Booking b) {
        return of(b, null, null, null, null, null);
    }

    public static BookingResponse of(Booking b, BookingCancellation cancelled, Instant pickupOpenUntil, List<PickupPlace> pickupPlaces, Instant now) {
        boolean canCancel = b.getStatus() == BookingStatus.CONFIRMED && b.getSessionStartAt().isAfter(now);
        return of(b, cancelled, pickupOpenUntil, pickupPlaces, canCancel ? b.refundAt(now) : null, canCancel ? b.refundFalls(now) : null);
    }

    private static BookingResponse of(Booking b, BookingCancellation cancelled, Instant pickupOpenUntil, List<PickupPlace> pickupPlaces,
                                      Long refundIfCancelled, Instant refundFallsAt) {
        return new BookingResponse(b.getId(), b.getActivityId(), b.getProviderId(), b.getActivityTitle(), b.getStatus(),
                b.getSessionStartAt(), b.getSessionEndAt(), b.getTravelers().adults(), b.getTravelers().children(),
                b.getParticipantsCount(), b.getTravelers().contactName(), b.getTravelers().contactPhone(),
                b.getUnitPriceAmount(), b.getUnitPriceCurrency(), b.getTotalAmount(), b.getTotalCurrency(),
                PickupResponse.of(b), pickupOpenUntil, pickupPlaces, b.getCancellationPolicy(), CancellationStep.of(b.getCancellationTerms()),
                b.getHoldExpiresAt(), b.getCreatedAt(), refundIfCancelled, refundFallsAt,
                cancelled == null ? null : cancelled.getCancelledBy(), cancelled == null ? null : cancelled.getRefundAmount(),
                cancelled == null || cancelled.getCancelledBy() != CancelledBy.PROVIDER ? null : cancelled.getReason());
    }
}
