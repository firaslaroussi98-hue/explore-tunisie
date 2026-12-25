package tn.exploretunisia.catalog.activity.adapter.in.web.dto;

import tn.exploretunisia.catalog.activity.domain.Activity;
import tn.exploretunisia.catalog.activity.domain.ActivityStatus;
import tn.exploretunisia.catalog.activity.domain.LanguageCode;

import java.math.BigDecimal;
import java.util.Set;
import java.util.UUID;

/** Compact representation used in search results and lists. */
public record ActivitySummaryResponse(
        UUID id,
        UUID providerId,
        String slug,
        String title,
        String summary,
        ActivityStatus status,
        UUID categoryId,
        UUID destinationId,
        int durationMinutes,
        int minParticipants,
        int maxParticipants,
        BigDecimal priceAmount,
        String priceCurrency,
        BigDecimal latitude,
        BigDecimal longitude,
        Set<LanguageCode> languages,
        Set<String> tags
) {

    public static ActivitySummaryResponse from(Activity a) {
        return new ActivitySummaryResponse(
                a.getId(), a.getProviderId(), a.getSlug(), a.getTitle(), a.getSummary(), a.getStatus(),
                a.getCategoryId(), a.getDestinationId(), a.getDurationMinutes(), a.getMinParticipants(),
                a.getMaxParticipants(), a.getPriceAmount(), a.getPriceCurrency(), a.getLatitude(),
                a.getLongitude(), a.getLanguages(), a.getTags());
    }
}
