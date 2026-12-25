package tn.exploretunisia.booking.schedule.adapter.in.web.dto;

import tn.exploretunisia.booking.schedule.domain.ActivitySchedule;
import tn.exploretunisia.booking.schedule.domain.ScheduleStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record ScheduleResponse(
        UUID id,
        UUID activityId,
        String activityTitle,
        Instant startAt,
        Instant endAt,
        int capacity,
        int reserved,
        int remainingCapacity,
        BigDecimal priceAmount,
        String priceCurrency,
        ScheduleStatus status
) {

    public static ScheduleResponse from(ActivitySchedule s) {
        return new ScheduleResponse(s.getId(), s.getActivityId(), s.getActivityTitle(), s.getStartAt(),
                s.getEndAt(), s.getCapacity(), s.getReserved(), s.remainingCapacity(), s.getPriceAmount(),
                s.getPriceCurrency(), s.getStatus());
    }
}
