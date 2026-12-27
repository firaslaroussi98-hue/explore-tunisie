package tn.exploretunisia.catalog.category.adapter.in.web.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import tn.exploretunisia.catalog.shared.web.Patterns;

public record CategoryContent(
        @NotBlank @Size(max = 100) @Pattern(regexp = Patterns.ONE_LINE) String nameFr,
        @NotBlank @Size(max = 100) @Pattern(regexp = Patterns.ONE_LINE) String nameAr,
        @NotBlank @Size(max = 100) @Pattern(regexp = Patterns.ONE_LINE) String nameEn,
        @NotNull @Min(0) @Max(100_000) Integer sortOrder,
        @NotNull Boolean active
) {
}
