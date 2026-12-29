package tn.exploretunisia.payment.earnings.adapter.in.web;

import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tn.exploretunisia.commons.security.CurrentPrincipal;
import tn.exploretunisia.commons.web.MonthRange;
import tn.exploretunisia.commons.web.PageResponse;
import tn.exploretunisia.payment.earnings.application.PartnerEarningsService;
import tn.exploretunisia.payment.earnings.application.port.out.Ledger;
import tn.exploretunisia.payment.earnings.application.port.out.PartnerLedger;

import java.time.YearMonth;
import java.util.List;

/** What a hotel sees of its shares. */
@RestController
@RequestMapping("/api/v1/partner/earnings")
public class PartnerEarningsController {

    private final PartnerEarningsService earnings;
    private final CurrentPrincipal principal;

    public PartnerEarningsController(PartnerEarningsService earnings, CurrentPrincipal principal) {
        this.earnings = earnings;
        this.principal = principal;
    }

    @GetMapping
    @Operation(summary = "What the site owes my hotel.")
    public PartnerAccountResponse mine() {
        return PartnerAccountResponse.of(earnings.account(principal.partnerId()));
    }

    @GetMapping("/entries")
    @Operation(summary = "How it came about, the newest first. A share has the month of the outing, never its date.")
    public PageResponse<PartnerEntryResponse> entries(@RequestParam(defaultValue = "0") @Min(0) @Max(100_000) int page,
                                                      @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return PartnerEntryResponse.forHotel(earnings.entries(principal.partnerId(), page, size));
    }

    /** @param currency of every amount */
    public record PartnerMonthsResponse(String currency, List<PartnerLedger.PartnerMonth> months) {
    }

    @GetMapping("/months")
    @Operation(summary = "What my hotel earned, by the month of the outing and by activity. At most 24 months; empty ones are left out.")
    public PartnerMonthsResponse months(@RequestParam YearMonth from, @RequestParam YearMonth to) {
        return new PartnerMonthsResponse(Ledger.CURRENCY, earnings.months(principal.partnerId(), new MonthRange(from, to)));
    }
}
