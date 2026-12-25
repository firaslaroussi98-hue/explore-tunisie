package tn.exploretunisia.booking.booking.adapter.in.web.dto;

import jakarta.validation.constraints.NotBlank;
import tn.exploretunisia.booking.booking.domain.ParticipantAgeGroup;

public record ParticipantRequest(
        @NotBlank String fullName,
        ParticipantAgeGroup ageGroup
) {
}
