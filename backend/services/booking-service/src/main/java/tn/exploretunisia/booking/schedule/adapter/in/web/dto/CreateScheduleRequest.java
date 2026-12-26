package tn.exploretunisia.booking.schedule.adapter.in.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.time.LocalDateTime;

public record CreateScheduleRequest(
        @Schema(description = "Date and time in Tunisia. The end follows from the duration of the activity.")
        @NotNull LocalDateTime startAt,
        @NotNull @Positive Integer capacity,
        @Schema(description = "In minor units, at most the approved price. Empty: the price of the activity.")
        @Positive Long priceAmount,
        @Schema(description = "How many more times, at the same time of each following week")
        @Min(0) @Max(51) int repeatWeeks
) {
}
