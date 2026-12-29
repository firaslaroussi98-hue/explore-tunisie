package tn.exploretunisia.payment.earnings.adapter.in.web;

import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tn.exploretunisia.commons.web.PageResponse;
import tn.exploretunisia.payment.earnings.application.PartnerEarningsService;
import tn.exploretunisia.payment.payment.adapter.in.web.dto.StaffNoteRequest;

import java.util.UUID;

/** Shares are paid by hand, like the providers. Everything written down here is also in the audit log. */
@RestController
@RequestMapping("/api/v1/admin/partner-earnings")
public class FinancePartnerController {

    private final PartnerEarningsService earnings;

    public FinancePartnerController(PartnerEarningsService earnings) {
        this.earnings = earnings;
    }

    @GetMapping
    @Operation(summary = "What the site owes each hotel, the largest amount first.")
    public PageResponse<PartnerAccountResponse> accounts(@RequestParam(defaultValue = "0") @Min(0) @Max(100_000) int page,
                                                         @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        var found = earnings.accounts(page, size);
        return PageResponse.of(found.items().stream().map(PartnerAccountResponse::of).toList(), page, size, found.totalElements());
    }

    @GetMapping("/{partnerId}")
    @Operation(summary = "What the site owes one hotel.")
    public PartnerAccountResponse account(@PathVariable UUID partnerId) {
        return PartnerAccountResponse.of(earnings.knownAccount(partnerId));
    }

    @GetMapping("/{partnerId}/entries")
    @Operation(summary = "How it came about, the newest first.")
    public PageResponse<PartnerEntryResponse> entries(@PathVariable UUID partnerId,
                                                      @RequestParam(defaultValue = "0") @Min(0) @Max(100_000) int page,
                                                      @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return PartnerEntryResponse.forFinance(earnings.entries(partnerId, page, size));
    }

    @PostMapping("/{partnerId}/payouts")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Write down money that was sent to a hotel. A repeated request with the same Idempotency-Key counts once.")
    public void payOut(@PathVariable UUID partnerId, @Valid @RequestBody PayoutRequest request,
                       @RequestHeader("Idempotency-Key") @NotBlank @Size(max = 100) String key) {
        earnings.payOut(partnerId, request.amount(), request.note().strip(), request.accountVersion(), key);
    }

    @PostMapping("/payouts/{entryId}/reversal")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Take a payout to a hotel back that was a mistake or did not arrive.")
    public void reverse(@PathVariable UUID entryId, @Valid @RequestBody StaffNoteRequest request) {
        earnings.reverse(entryId, request.note().strip());
    }
}
