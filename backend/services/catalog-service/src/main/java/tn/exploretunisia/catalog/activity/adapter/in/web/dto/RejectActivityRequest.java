package tn.exploretunisia.catalog.activity.adapter.in.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record RejectActivityRequest(@NotNull Long version, @NotBlank @Size(max = 500) String reason) {
}
