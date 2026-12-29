package tn.exploretunisia.payment.rate.adapter.in.web;

import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tn.exploretunisia.commons.web.PageResponse;
import tn.exploretunisia.payment.rate.application.EuroRateService;

/** Nothing is ever paid with this rate. */
@RestController
public class EuroRateController {

    private final EuroRateService rates;

    EuroRateController(EuroRateService rates) {
        this.rates = rates;
    }

    @GetMapping("/api/v1/euro-rate")
    @Operation(summary = "To show about how many euros a price is. Empty when the last rate is older than two weeks.")
    public EuroRateResponse current() {
        return rates.current().map(EuroRateResponse::of).orElse(EuroRateResponse.NONE);
    }

    @GetMapping("/api/v1/admin/euro-rates")
    @Operation(summary = "The rates that were entered, the newest first.")
    public PageResponse<EuroRateResponse> list(@RequestParam(defaultValue = "0") @Min(0) @Max(100_000) int page,
                                               @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        var found = rates.list(page, size);
        return PageResponse.of(found.items().stream().map(EuroRateResponse::of).toList(), page, size, found.totalElements());
    }

    @PostMapping("/api/v1/admin/euro-rates")
    @Operation(summary = "Enter a new rate, also the same one again: it counts for two weeks.")
    public EuroRateResponse enter(@Valid @RequestBody EuroRateRequest request) {
        return EuroRateResponse.of(rates.enter(request.millimesPerEuro(), request.confirmed()));
    }
}
