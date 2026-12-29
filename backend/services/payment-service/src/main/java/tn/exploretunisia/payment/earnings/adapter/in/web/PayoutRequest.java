package tn.exploretunisia.payment.earnings.adapter.in.web;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record PayoutRequest(@NotNull @Positive Long amount,
                            @Schema(description = "For example the number of the transfer. The provider or the hotel reads it.") @NotBlank @Size(max = 500) String note,
                            @Schema(description = "Of the bank details that were opened; empty when it was paid another way") Long accountVersion) {
}
