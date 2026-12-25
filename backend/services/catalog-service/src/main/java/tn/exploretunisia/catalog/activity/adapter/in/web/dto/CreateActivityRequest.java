package tn.exploretunisia.catalog.activity.adapter.in.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

import java.util.UUID;

public record CreateActivityRequest(
        @NotBlank
        @Pattern(regexp = "[a-z0-9]+(?:-[a-z0-9]+)*",
                message = "slug must be lowercase alphanumeric words separated by hyphens")
        String slug,

        @NotNull UUID categoryId,
        @NotNull UUID destinationId
) {
}
