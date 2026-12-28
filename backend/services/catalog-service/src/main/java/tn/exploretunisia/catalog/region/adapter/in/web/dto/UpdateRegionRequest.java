package tn.exploretunisia.catalog.region.adapter.in.web.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

/** @param version the one that was read; a newer one refuses the change */
public record UpdateRegionRequest(
        @NotNull Long version,
        @NotNull @Valid RegionContent content
) {
}
