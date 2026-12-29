package tn.exploretunisia.catalog.region.adapter.in.web.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import tn.exploretunisia.catalog.shared.web.Patterns;
import tn.exploretunisia.catalog.validity.domain.Validity;

import java.time.LocalDate;

public record RegionContent(
        @NotBlank @Size(max = 100) @Pattern(regexp = Patterns.ONE_LINE) String nameFr,
        @NotBlank @Size(max = 100) @Pattern(regexp = Patterns.ONE_LINE) String nameAr,
        @NotBlank @Size(max = 100) @Pattern(regexp = Patterns.ONE_LINE) String nameEn,
        @NotBlank @Size(max = 1000) String summaryFr,
        @NotBlank @Size(max = 1000) String summaryAr,
        @NotBlank @Size(max = 1000) String summaryEn,
        @NotNull @Min(0) @Max(100_000) Integer sortOrder,
        @Schema(description = "The first day; empty for today") LocalDate validFrom,
        @Schema(description = "The first day on which it no longer counts; empty for no end") LocalDate validTo
) {

    @AssertTrue(message = "The end cannot be before the start")
    @JsonIgnore
    public boolean isInOrder() {
        return validFrom == null || validTo == null || !validTo.isBefore(validFrom);
    }

    /** @param before what it was; null when it is new */
    public Validity validity(Validity before, LocalDate today) {
        return new Validity(validFrom != null ? validFrom : before != null ? before.getFrom() : today, validTo);
    }
}
