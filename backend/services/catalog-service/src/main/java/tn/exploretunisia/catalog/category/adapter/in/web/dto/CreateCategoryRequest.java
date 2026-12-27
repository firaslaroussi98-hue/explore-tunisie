package tn.exploretunisia.catalog.category.adapter.in.web.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import tn.exploretunisia.catalog.shared.web.Patterns;

/** @param code the end of the address of its page; it never changes */
public record CreateCategoryRequest(
        @NotBlank @Size(max = 64) @Pattern(regexp = Patterns.ADDRESS) String code,
        @NotNull @Valid CategoryContent content
) {
}
