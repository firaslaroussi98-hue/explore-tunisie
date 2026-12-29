package tn.exploretunisia.payment.rate.adapter.in.web;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import tn.exploretunisia.payment.rate.domain.EuroRate;

import java.time.Instant;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record EuroRateResponse(
        @Schema(description = "What a euro costs: 3380 is 3.380 dinars. Empty when there is no rate of the last two weeks.") Integer millimesPerEuro,
        Instant enteredAt,
        Instant validUntil) {

    static final EuroRateResponse NONE = new EuroRateResponse(null, null, null);

    static EuroRateResponse of(EuroRate rate) {
        return new EuroRateResponse(rate.millimesPerEuro(), rate.enteredAt(), rate.validUntil());
    }
}
