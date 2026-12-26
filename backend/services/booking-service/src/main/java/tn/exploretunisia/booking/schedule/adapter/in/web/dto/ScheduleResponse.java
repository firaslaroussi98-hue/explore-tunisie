package tn.exploretunisia.booking.schedule.adapter.in.web.dto;

import tn.exploretunisia.booking.activity.domain.ActivityCopy;
import tn.exploretunisia.booking.schedule.domain.ActivitySchedule;

import java.time.Instant;
import java.util.UUID;

/** A session that travelers can book. */
public record ScheduleResponse(
        UUID id,
        UUID activityId,
        Instant startAt,
        Instant endAt,
        Instant bookingClosesAt,
        int remainingCapacity,
        long priceAmount,
        String priceCurrency
) {

    public static ScheduleResponse of(ActivitySchedule s, ActivityCopy activity) {
        return new ScheduleResponse(s.getId(), s.getActivityId(), s.getStartAt(), s.getEndAt(), s.getBookingClosesAt(),
                activity.placesLeft(s.getCapacity(), s.getReserved()), activity.priceOf(s.getOwnPriceAmount()), activity.priceCurrency());
    }
}
