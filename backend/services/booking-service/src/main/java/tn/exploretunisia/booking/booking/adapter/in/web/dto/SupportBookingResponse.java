package tn.exploretunisia.booking.booking.adapter.in.web.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import tn.exploretunisia.booking.booking.domain.Booking;
import tn.exploretunisia.booking.booking.domain.BookingCancellation;
import tn.exploretunisia.booking.booking.domain.BookingStatus;
import tn.exploretunisia.booking.booking.domain.CancelledBy;
import tn.exploretunisia.booking.schedule.domain.ActivitySchedule;
import tn.exploretunisia.booking.schedule.domain.ScheduleStatus;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** For support staff. It says nothing about who booked. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record SupportBookingResponse(
        UUID id,
        UUID scheduleId,
        String activityTitle,
        BookingStatus status,
        Instant sessionStartAt,
        Instant sessionEndAt,
        int participantsCount,
        long totalAmount,
        String totalCurrency,
        String cancellationPolicy,
        @Schema(description = "The rule of this booking, the earliest step first") List<CancellationStep> cancellationSteps,
        Instant createdAt,
        @Schema(description = "What the rule gives back now. Only for a paid booking that can be cancelled.") Long refundByRule,
        CancelledBy cancelledBy,
        Instant cancelledAt,
        @Schema(description = "What was to be given back. Empty when nobody had paid.") Long refundAmount,
        ScheduleStatus sessionStatus,
        boolean sessionCancellable,
        @Schema(description = "Paid bookings of the same session, this one included") int sessionPaidBookings
) {

    public static SupportBookingResponse of(Booking b, BookingCancellation cancelled, ActivitySchedule session, int paidBookings, Instant now) {
        return new SupportBookingResponse(b.getId(), b.getScheduleId(), b.getActivityTitle(), b.getStatus(), b.getSessionStartAt(),
                b.getSessionEndAt(), b.getParticipantsCount(), b.getTotalAmount(), b.getTotalCurrency(), b.getCancellationPolicy(),
                CancellationStep.of(b.getCancellationTerms()),
                b.getCreatedAt(), b.getStatus() == BookingStatus.CONFIRMED ? b.refundAt(now) : null,
                cancelled == null ? null : cancelled.getCancelledBy(), cancelled == null ? null : cancelled.getCancelledAt(),
                cancelled == null ? null : cancelled.getRefundAmount(), session.getStatus(), session.canBeCancelled(now), paidBookings);
    }
}
