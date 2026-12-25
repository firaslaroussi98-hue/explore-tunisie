package tn.exploretunisia.booking.schedule.adapter.in.web.dto;

import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

import java.time.Instant;

public record CreateScheduleRequest(
        @NotNull Instant startAt,
        @NotNull Instant endAt,
        @Min(1) int capacity,
        @NotNull @Positive Long priceAmount,
        @NotBlank @Pattern(regexp = "[A-Z]{3}") String priceCurrency
) {
}
