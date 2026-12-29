package tn.exploretunisia.payment.rate.adapter.in.web;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record EuroRateRequest(
        @Schema(description = "3380 is 3.380 dinars for a euro") @NotNull @Min(1000) @Max(9999) Integer millimesPerEuro,
        @Schema(description = "True after 409 EURO_RATE_UNUSUAL, when the rate is right nevertheless") boolean confirmed) {
}
