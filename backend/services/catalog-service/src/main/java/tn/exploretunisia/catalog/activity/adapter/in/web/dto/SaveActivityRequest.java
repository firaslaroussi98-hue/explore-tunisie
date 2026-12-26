package tn.exploretunisia.catalog.activity.adapter.in.web.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import tn.exploretunisia.catalog.activity.domain.ActivityContent;
import tn.exploretunisia.catalog.activity.domain.ActivityText;
import tn.exploretunisia.catalog.activity.domain.CancellationPolicy;
import tn.exploretunisia.catalog.activity.domain.LanguageCode;
import tn.exploretunisia.catalog.activity.domain.TextLanguage;

import java.math.BigDecimal;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The whole version, also when little changed. Values may be missing in a draft; what is there must be valid.
 *
 * @param version the one that was on the screen; required for an existing activity
 * @param priceAmount per person, in millimes
 */
public record SaveActivityRequest(
        Long version,
        @NotNull UUID categoryId,
        @NotNull UUID destinationId,
        @Min(1) @Max(43_200) Integer durationMinutes,
        @Min(1) @Max(500) Integer minParticipants,
        @Min(1) @Max(500) Integer maxParticipants,
        @Min(1) @Max(100_000_000) Long priceAmount,
        @DecimalMin("-90") @DecimalMax("90") @Digits(integer = 2, fraction = 6) BigDecimal latitude,
        @DecimalMin("-180") @DecimalMax("180") @Digits(integer = 3, fraction = 6) BigDecimal longitude,
        CancellationPolicy cancellationPolicy,
        Set<@NotNull LanguageCode> languages,
        @Size(max = 10) Set<@NotNull @Size(min = 1, max = 64) String> tags,
        @NotNull TextLanguage originalLanguage,
        Map<TextLanguage, @Valid Text> texts,
        @Size(max = ActivityContent.MAX_PHOTOS) List<@NotNull UUID> photos
) {

    public record Text(@Size(max = 120) String title, @Size(max = 300) String summary,
                       @Size(max = 5000) String description, @Size(max = 300) String meetingPoint,
                       @Size(max = 2000) String included, @Size(max = 2000) String excluded,
                       @Size(max = 2000) String requirements) {
    }

    public ActivityContent toContent() {
        Map<TextLanguage, ActivityText> written = new EnumMap<>(TextLanguage.class);
        if (texts != null) {
            texts.forEach((language, text) -> {
                if (text != null) {
                    written.put(language, new ActivityText(text.title(), text.summary(), text.description(),
                            text.meetingPoint(), text.included(), text.excluded(), text.requirements()));
                }
            });
        }
        return new ActivityContent(categoryId, destinationId, durationMinutes, minParticipants, maxParticipants,
                priceAmount, latitude, longitude, cancellationPolicy, languages, tags, originalLanguage, written, photos);
    }
}
