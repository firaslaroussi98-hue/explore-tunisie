package tn.exploretunisia.catalog.destination.adapter.in.web.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import tn.exploretunisia.catalog.shared.web.Patterns;

/** @param slug the end of the address of its page; it never changes */
public record CreateDestinationRequest(
        @NotBlank @Size(max = 96) @Pattern(regexp = Patterns.ADDRESS) String slug,
        @NotNull @Valid DestinationContent content
) {
}
