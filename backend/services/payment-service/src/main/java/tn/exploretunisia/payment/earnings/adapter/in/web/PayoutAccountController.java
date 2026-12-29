package tn.exploretunisia.payment.earnings.adapter.in.web;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import tn.exploretunisia.commons.security.CurrentPrincipal;
import tn.exploretunisia.payment.earnings.application.PayoutAccountService;
import tn.exploretunisia.payment.earnings.application.port.out.PayoutAccounts;
import tn.exploretunisia.payment.earnings.domain.Payee;

import java.time.Instant;
import java.util.UUID;

/** The bank details of a provider or a hotel. */
@RestController
class PayoutAccountController {

    record PayoutAccountRequest(@NotBlank @Size(max = 100) String holder,
                                @Schema(description = "The 20 digits of the RIB, or the Tunisian IBAN") @NotBlank @Size(max = 50) String number) {
        /** Never the number in a log. */
        @Override
        public String toString() {
            return "PayoutAccountRequest";
        }
    }

    /** @param lastDigits empty when there is no account yet */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    record PayoutAccountResponse(String lastDigits, Instant changedAt,
                                 @Schema(description = "Whether the last login is recent enough to change it") boolean freshLogin) {
    }

    record OpenedPayoutAccountResponse(String holder, String iban,
                                       @Schema(description = "To be repeated when the payout is written down") long version, Instant changedAt) {
        @Override
        public String toString() {
            return "OpenedPayoutAccountResponse";
        }
    }

    private final PayoutAccountService accounts;
    private final CurrentPrincipal principal;

    PayoutAccountController(PayoutAccountService accounts, CurrentPrincipal principal) {
        this.accounts = accounts;
        this.principal = principal;
    }

    @GetMapping("/api/v1/provider/payout-account")
    @Operation(summary = "Where my money is sent: only the last digits.")
    PayoutAccountResponse mine() {
        return response(accounts.summary(Payee.provider(principal.providerId())).orElse(null));
    }

    @PutMapping("/api/v1/provider/payout-account")
    @Operation(summary = "Change where my money is sent. Needs a login of the last five minutes.")
    PayoutAccountResponse change(@Valid @RequestBody PayoutAccountRequest request) {
        return response(accounts.change(Payee.provider(principal.providerId()), request.holder(), request.number()));
    }

    @GetMapping("/api/v1/partner/payout-account")
    @Operation(summary = "Where the shares of my hotel are sent: only the last digits.")
    PayoutAccountResponse ofMyHotel() {
        return response(accounts.summary(Payee.partner(principal.partnerId())).orElse(null));
    }

    @PutMapping("/api/v1/partner/payout-account")
    @Operation(summary = "Change where the shares of my hotel are sent. Needs a login of the last five minutes.")
    PayoutAccountResponse changeOfMyHotel(@Valid @RequestBody PayoutAccountRequest request) {
        return response(accounts.change(Payee.partner(principal.partnerId()), request.holder(), request.number()));
    }

    @PostMapping("/api/v1/admin/earnings/{providerId}/payout-account/opening")
    @Operation(summary = "Open the bank details of a provider. Each opening is in the audit log.")
    OpenedPayoutAccountResponse open(@PathVariable UUID providerId) {
        return opened(Payee.provider(providerId));
    }

    @PostMapping("/api/v1/admin/partner-earnings/{partnerId}/payout-account/opening")
    @Operation(summary = "Open the bank details of a hotel. Each opening is in the audit log.")
    OpenedPayoutAccountResponse openOfHotel(@PathVariable UUID partnerId) {
        return opened(Payee.partner(partnerId));
    }

    private OpenedPayoutAccountResponse opened(Payee payee) {
        PayoutAccounts.Opened opened = accounts.open(payee);
        return new OpenedPayoutAccountResponse(opened.account().holder(), opened.account().iban(), opened.summary().version(),
                opened.summary().changedAt());
    }

    private PayoutAccountResponse response(PayoutAccounts.Summary account) {
        return new PayoutAccountResponse(account == null ? null : account.lastDigits(), account == null ? null : account.changedAt(),
                accounts.isFresh());
    }
}
