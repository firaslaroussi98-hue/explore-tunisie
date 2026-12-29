package tn.exploretunisia.payment.earnings.adapter.in.web;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import tn.exploretunisia.payment.earnings.application.PartnerEarningsService.Account;

import java.util.UUID;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record PartnerAccountResponse(@Schema(description = "The hotel") UUID id, String name,
                                     @Schema(description = "What the site owes, in minor units") long balance, String currency,
                                     @Schema(description = "The last digits of the bank account; empty without one") String accountDigits) {

    static PartnerAccountResponse of(Account account) {
        return new PartnerAccountResponse(account.partnerId(), account.name(), account.balance(), account.currency(), account.accountDigits());
    }
}
