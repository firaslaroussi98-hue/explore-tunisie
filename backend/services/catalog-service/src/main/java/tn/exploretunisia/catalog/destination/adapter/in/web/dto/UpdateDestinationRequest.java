package tn.exploretunisia.catalog.destination.adapter.in.web.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

/** @param version the one that was read; a newer one refuses the change */
public record UpdateDestinationRequest(
        @NotNull Long version,
        @NotNull @Valid DestinationContent content
) {
}
