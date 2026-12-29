package tn.exploretunisia.catalog.activity.adapter.in.web.dto;

import io.swagger.v3.oas.annotations.Parameter;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import org.springframework.format.annotation.DateTimeFormat;
import tn.exploretunisia.catalog.activity.application.ActivitySearchFilter;
import tn.exploretunisia.catalog.activity.application.Near;
import tn.exploretunisia.catalog.activity.domain.LanguageCode;

import java.time.LocalDate;
import java.util.UUID;

/** What stands in the address of a search. Everything is optional. */
public record ActivitySearchRequest(
        UUID categoryId,
        UUID regionId,
        UUID destinationId,
        UUID providerId,
        @PositiveOrZero Long minPrice,
        @PositiveOrZero Long maxPrice,
        @PositiveOrZero Integer minDuration,
        @PositiveOrZero Integer maxDuration,
        @Positive Integer people,
        LanguageCode language,
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) @Parameter(description = "A day in Tunisia with a free session") LocalDate date,
        @Size(max = 100) String q,
        @Positive @Max(1000) @Parameter(description = "Kilometres around the position in the header; 50 when it is missing") Integer withinKm,
        @Parameter(description = "true: only trips with nights; false: only what ends on its day") Boolean withNights
) {
    private static final int USUAL_DISTANCE = 50;

    @AssertTrue(message = "The date must be between 2000 and 2100")
    @Parameter(hidden = true)
    public boolean isDateReasonable() {
        return date == null || date.getYear() >= 2000 && date.getYear() <= 2100;
    }

    public ActivitySearchFilter around(VisitorPosition position) {
        Near near = position == null ? null : new Near(position.latitude().doubleValue(), position.longitude().doubleValue(),
                withinKm == null ? USUAL_DISTANCE : withinKm);
        return new ActivitySearchFilter(categoryId, regionId, destinationId, providerId, minPrice, maxPrice, minDuration, maxDuration,
                people, language, date, q, near, withNights);
    }
}
