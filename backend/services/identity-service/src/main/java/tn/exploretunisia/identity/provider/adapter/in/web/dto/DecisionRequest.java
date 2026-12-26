package tn.exploretunisia.identity.provider.adapter.in.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** @param version the version of the application the staff member read */
public record DecisionRequest(@NotNull Long version, @NotBlank @Size(max = 2000) String reason) {
}
