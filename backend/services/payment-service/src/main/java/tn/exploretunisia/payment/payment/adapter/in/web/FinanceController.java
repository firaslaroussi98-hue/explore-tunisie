package tn.exploretunisia.payment.payment.adapter.in.web;

import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tn.exploretunisia.commons.web.PageResponse;
import tn.exploretunisia.payment.payment.adapter.in.web.dto.AttemptResponse;
import tn.exploretunisia.payment.payment.adapter.in.web.dto.RefundResponse;
import tn.exploretunisia.payment.payment.adapter.in.web.dto.StaffNoteRequest;
import tn.exploretunisia.payment.payment.application.FinanceService;
import tn.exploretunisia.payment.payment.application.AttemptService;
import tn.exploretunisia.payment.payment.application.RefundService;

import java.util.UUID;

/** What the program could not clear by itself. Everything done here is written to the audit log. */
@RestController
@RequestMapping("/api/v1/admin")
public class FinanceController {

    private final FinanceService finance;
    private final AttemptService attempts;
    private final RefundService refunds;

    public FinanceController(FinanceService finance, AttemptService attempts, RefundService refunds) {
        this.finance = finance;
        this.attempts = attempts;
        this.refunds = refunds;
    }

    @GetMapping("/payments/to-check")
    @Operation(summary = "Payments whose result is not clear, the oldest first.")
    public PageResponse<AttemptResponse> toCheck(@RequestParam(defaultValue = "0") @Min(0) @Max(100_000) int page,
                                                 @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return page(finance.toCheck(PageRequest.of(page, size)).map(one -> AttemptResponse.of(one.attempt(), one.payment())));
    }

    @PostMapping("/payments/to-check/{attemptId}/check")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Ask the payment company again.")
    public void check(@PathVariable UUID attemptId) {
        attempts.checkByStaff(attemptId);
    }

    @PostMapping("/payments/to-check/{attemptId}/close")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "The payment company was asked another way: there is no money to keep.")
    public void close(@PathVariable UUID attemptId, @Valid @RequestBody StaffNoteRequest request) {
        attempts.closeByStaff(attemptId, request.note().strip());
    }

    @GetMapping("/refunds")
    @Operation(summary = "Refunds, the oldest first.")
    public PageResponse<RefundResponse> refunds(@RequestParam(defaultValue = "TO_HANDLE") FinanceService.Refunds status,
                                                @RequestParam(defaultValue = "0") @Min(0) @Max(100_000) int page,
                                                @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return page(finance.refunds(status, PageRequest.of(page, size))
                .map(one -> RefundResponse.of(one.refund(), one.payment(), one.attempt())));
    }

    @PostMapping("/refunds/{refundId}/send-again")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "The money was not sent: try once more.")
    public void sendAgain(@PathVariable UUID refundId) {
        refunds.sendAgain(refundId);
    }

    @PostMapping("/refunds/{refundId}/complete")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "The money went back, by the payment company or another way.")
    public void complete(@PathVariable UUID refundId, @Valid @RequestBody StaffNoteRequest request) {
        refunds.completeByHand(refundId, request.note().strip());
    }

    private static <T> PageResponse<T> page(Page<T> page) {
        return PageResponse.of(page.getContent(), page.getNumber(), page.getSize(), page.getTotalElements());
    }
}
