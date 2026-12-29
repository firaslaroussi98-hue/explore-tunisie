package tn.exploretunisia.catalog.destination.adapter.in.web.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import tn.exploretunisia.catalog.shared.web.Patterns;
import tn.exploretunisia.catalog.validity.domain.Validity;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record DestinationContent(
        @NotBlank @Size(max = 100) @Pattern(regexp = Patterns.ONE_LINE) String nameFr,
        @NotBlank @Size(max = 100) @Pattern(regexp = Patterns.ONE_LINE) String nameAr,
        @NotBlank @Size(max = 100) @Pattern(regexp = Patterns.ONE_LINE) String nameEn,
        @NotBlank @Size(max = 1000) String summaryFr,
        @NotBlank @Size(max = 1000) String summaryAr,
        @NotBlank @Size(max = 1000) String summaryEn,
        @Size(max = 128) @Pattern(regexp = Patterns.ONE_LINE) String governorate,
        @NotNull UUID regionId,
        @DecimalMin("-90") @DecimalMax("90") @Digits(integer = 2, fraction = 6) BigDecimal latitude,
        @DecimalMin("-180") @DecimalMax("180") @Digits(integer = 3, fraction = 6) BigDecimal longitude,
        @NotNull @Min(0) @Max(100_000) Integer sortOrder,
        @Schema(description = "The first day; empty for today") LocalDate validFrom,
        @Schema(description = "The first day on which it no longer counts; empty for no end") LocalDate validTo
) {

    @AssertTrue(message = "A position needs both numbers")
    @JsonIgnore
    public boolean isPositionComplete() {
        return (latitude == null) == (longitude == null);
    }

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
