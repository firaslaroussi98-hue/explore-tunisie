package tn.exploretunisia.booking.schedule.adapter.in.web.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

import java.math.BigDecimal;
import java.time.Instant;

public record CreateScheduleRequest(
        @NotNull Instant startAt,
        @NotNull Instant endAt,
        @Min(1) int capacity,
        @NotNull @DecimalMin("0.01") BigDecimal priceAmount,
        @NotBlank @Pattern(regexp = "[A-Z]{3}") String priceCurrency
) {
}
