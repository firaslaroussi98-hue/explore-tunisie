package tn.exploretunisia.booking.booking.adapter.in.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;

public record CancellationRequest(
        @Size(max = 500) String reason,
        @Schema(description = "What the traveler was told comes back, in minor units. Needed for a paid booking.") Long refundAmount
) {
}
