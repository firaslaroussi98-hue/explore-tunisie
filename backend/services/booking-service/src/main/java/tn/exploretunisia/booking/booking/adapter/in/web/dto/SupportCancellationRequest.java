package tn.exploretunisia.booking.booking.adapter.in.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import tn.exploretunisia.booking.booking.application.BookingService.SupportRefund;

public record SupportCancellationRequest(
        @NotNull SupportRefund refund,
        @Schema(description = "The amount that was shown. Needed for a paid booking.") Long refundAmount,
        @Schema(description = "Kept for good in the audit log, so it must not name anybody") @NotBlank @Size(max = 500) String reason
) {
}
