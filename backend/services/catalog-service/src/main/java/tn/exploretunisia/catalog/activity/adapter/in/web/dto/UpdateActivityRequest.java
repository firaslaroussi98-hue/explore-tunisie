package tn.exploretunisia.catalog.activity.adapter.in.web.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import tn.exploretunisia.catalog.activity.domain.LanguageCode;

import java.math.BigDecimal;
import java.util.Set;

public record UpdateActivityRequest(
        @NotBlank String title,
        String summary,
        String description,

        @Min(1) int durationMinutes,
        @Min(1) int minParticipants,
        @Min(1) int maxParticipants,

        @NotNull @DecimalMin(value = "0.01") BigDecimal priceAmount,
        @NotBlank @Pattern(regexp = "[A-Z]{3}") String priceCurrency,

        String meetingPoint,
        BigDecimal latitude,
        BigDecimal longitude,
        String cancellationPolicyCode,

        String includedItems,
        String excludedItems,
        String requirements,

        Set<LanguageCode> languages,
        Set<String> tags
) {
}
