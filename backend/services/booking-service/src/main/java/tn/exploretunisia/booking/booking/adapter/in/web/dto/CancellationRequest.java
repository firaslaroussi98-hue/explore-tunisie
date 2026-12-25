package tn.exploretunisia.booking.booking.adapter.in.web.dto;

import jakarta.validation.constraints.Size;

public record CancellationRequest(@Size(max = 500) String reason) {
}
