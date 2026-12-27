package tn.exploretunisia.payment.earnings.adapter.in.web;

import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tn.exploretunisia.commons.security.CurrentPrincipal;
import tn.exploretunisia.commons.web.MonthRange;
import tn.exploretunisia.commons.web.PageResponse;
import tn.exploretunisia.payment.earnings.application.EarningsService;
import tn.exploretunisia.payment.earnings.application.port.out.Ledger;

import java.time.YearMonth;
import java.util.List;

@RestController
@RequestMapping("/api/v1/provider/earnings")
public class ProviderEarningsController {

    private final EarningsService earnings;
    private final CurrentPrincipal principal;

    public ProviderEarningsController(EarningsService earnings, CurrentPrincipal principal) {
        this.earnings = earnings;
        this.principal = principal;
    }

    @GetMapping
    @Operation(summary = "What the site owes me.")
    public AccountResponse mine() {
        return AccountResponse.of(earnings.account(principal.providerId()));
    }

    @GetMapping("/entries")
    @Operation(summary = "How it came about, the newest first.")
    public PageResponse<LedgerEntryResponse> entries(@RequestParam(defaultValue = "0") @Min(0) @Max(100_000) int page,
                                                     @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return LedgerEntryResponse.of(earnings.entries(principal.providerId(), page, size));
    }

    @GetMapping(value = "/statement", produces = "text/csv;charset=UTF-8")
    @Operation(summary = "Every line of these months, for my accountant. At most 24 months.")
    public ResponseEntity<String> statement(@RequestParam YearMonth from, @RequestParam YearMonth to,
                                            @RequestParam(defaultValue = "fr") @Pattern(regexp = "fr|ar|en") String language) {
        String csv = StatementWriter.write(earnings.statement(principal.providerId(), new MonthRange(from, to)), language);
        return ResponseEntity.ok().header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"statement-" + from + "-" + to + ".csv\"").body(csv);
    }

    /** @param currency of every amount */
    public record EarningsMonthsResponse(String currency, List<Ledger.Month> months) {
    }

    @GetMapping("/months")
    @Operation(summary = "What I earned, by the month of the outing. At most 24 months; those without earnings are left out.")
    public EarningsMonthsResponse months(@RequestParam YearMonth from, @RequestParam YearMonth to) {
        return new EarningsMonthsResponse(Ledger.CURRENCY, earnings.months(principal.providerId(), new MonthRange(from, to)));
    }
}
