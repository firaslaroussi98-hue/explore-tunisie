package tn.exploretunisia.catalog.category.adapter.in.web.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

/** @param version the one that was read; a newer one refuses the change */
public record UpdateCategoryRequest(
        @NotNull Long version,
        @NotNull @Valid CategoryContent content
) {
}
