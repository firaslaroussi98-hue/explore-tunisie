package tn.exploretunisia.catalog.activity.adapter.in.web.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import tn.exploretunisia.catalog.activity.domain.LanguageCode;
import tn.exploretunisia.catalog.activity.domain.TextLanguage;
import tn.exploretunisia.catalog.rating.domain.Rating;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Compact public representation used in search results and lists.
 *
 * @param texts only the languages the provider wrote; the page falls back to the original
 * @param rating of published reviews; empty without any
 * @param distanceKm only in a search around somebody
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ActivitySummaryResponse(
        UUID id,
        UUID providerId,
        String slug,
        TextLanguage originalLanguage,
        Map<TextLanguage, Text> texts,
        UUID categoryId,
        UUID destinationId,
        int durationMinutes,
        int minParticipants,
        int maxParticipants,
        long priceAmount,
        String priceCurrency,
        BigDecimal latitude,
        BigDecimal longitude,
        Set<LanguageCode> languages,
        Set<String> tags,
        PhotoResponse photo,
        Rating rating,
        Integer distanceKm,
        int nights
) {

    public record Text(String title, String summary) {
    }
}
