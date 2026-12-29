package tn.exploretunisia.booking.schedule.adapter.in.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import tn.exploretunisia.booking.activity.domain.ActivityCopy;
import tn.exploretunisia.booking.schedule.domain.ActivitySchedule;
import tn.exploretunisia.booking.schedule.domain.ScheduleStatus;

import java.time.Instant;
import java.util.UUID;

public record ProviderScheduleResponse(
        UUID id,
        UUID activityId,
        String activityTitle,
        Instant startAt,
        Instant endAt,
        Instant bookingClosesAt,
        ScheduleStatus status,
        int capacity,
        @Schema(description = "Places of confirmed bookings and of those waiting for payment") int reserved,
        long priceAmount,
        String priceCurrency,
        int maxParticipants,
        @Schema(description = "False while the activity is suspended or archived: nobody can book") boolean activityAvailable
) {

    public static ProviderScheduleResponse of(ActivitySchedule s, ActivityCopy activity) {
        return new ProviderScheduleResponse(s.getId(), s.getActivityId(), activity.title(), s.getStartAt(), s.getEndAt(),
                s.getBookingClosesAt(), s.getStatus(), s.getCapacity(), s.getReserved(),
                activity.priceOf(s.getOwnPriceAmount()), activity.priceCurrency(), activity.maxParticipants(),
                activity.isBookable(s.length()));
    }
}
