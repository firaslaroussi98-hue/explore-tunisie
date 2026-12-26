package tn.exploretunisia.catalog.activity.adapter.in.web.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import tn.exploretunisia.catalog.activity.domain.Activity;
import tn.exploretunisia.catalog.activity.domain.ActivityStatus;
import tn.exploretunisia.catalog.activity.domain.LanguageCode;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Full activity representation. {@code statusHistory} is only populated for
 * provider/admin callers and is omitted for public responses.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ActivityDetailResponse(
        UUID id,
        UUID providerId,
        String providerName,
        String slug,
        String title,
        String summary,
        String description,
        ActivityStatus status,
        UUID categoryId,
        UUID destinationId,
        int durationMinutes,
        int minParticipants,
        int maxParticipants,
        Long priceAmount,
        String priceCurrency,
        String meetingPoint,
        BigDecimal latitude,
        BigDecimal longitude,
        String cancellationPolicyCode,
        String includedItems,
        String excludedItems,
        String requirements,
        Set<LanguageCode> languages,
        Set<String> tags,
        Instant publishedAt,
        List<ActivityMediaResponse> media,
        List<ActivityStatusHistoryResponse> statusHistory
) {

    public static ActivityDetailResponse from(Activity a, String providerName, List<ActivityMediaResponse> media,
                                              List<ActivityStatusHistoryResponse> statusHistory) {
        return new ActivityDetailResponse(
                a.getId(), a.getProviderId(), providerName, a.getSlug(), a.getTitle(), a.getSummary(), a.getDescription(),
                a.getStatus(), a.getCategoryId(), a.getDestinationId(), a.getDurationMinutes(),
                a.getMinParticipants(), a.getMaxParticipants(), a.getPriceAmount(), a.getPriceCurrency(),
                a.getMeetingPoint(), a.getLatitude(), a.getLongitude(), a.getCancellationPolicyCode(),
                a.getIncludedItems(), a.getExcludedItems(), a.getRequirements(), a.getLanguages(), a.getTags(),
                a.getPublishedAt(), media, statusHistory);
    }
}
