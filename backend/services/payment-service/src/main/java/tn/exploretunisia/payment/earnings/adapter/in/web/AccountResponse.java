package tn.exploretunisia.payment.earnings.adapter.in.web;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import tn.exploretunisia.payment.earnings.application.EarningsService.Account;

import java.util.UUID;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record AccountResponse(@Schema(description = "The provider") UUID id, String businessName,
                              @Schema(description = "What the site owes, in minor units") long balance, String currency,
                              @Schema(description = "The last digits of the bank account; empty without one") String accountDigits) {

    static AccountResponse of(Account account) {
        return new AccountResponse(account.providerId(), account.businessName(), account.balance(), account.currency(), account.accountDigits());
    }
}
