package tn.exploretunisia.catalog.activity.adapter.in.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** The provider reads it. */
public record ReasonRequest(@NotBlank @Size(max = 500) String reason) {
}
