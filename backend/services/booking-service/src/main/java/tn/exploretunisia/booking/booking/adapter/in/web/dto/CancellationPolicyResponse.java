package tn.exploretunisia.booking.booking.adapter.in.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

public record CancellationPolicyResponse(
        String policy,
        @Schema(description = "The earliest first. After the last one nothing comes back.") List<CancellationStep> steps
) {
}
