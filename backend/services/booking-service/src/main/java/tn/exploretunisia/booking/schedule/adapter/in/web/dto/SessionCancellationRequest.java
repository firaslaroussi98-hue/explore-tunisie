package tn.exploretunisia.booking.schedule.adapter.in.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SessionCancellationRequest(
        @Schema(description = "When the provider cancels, the travelers read it") @NotBlank @Size(max = 500) String reason
) {
}
