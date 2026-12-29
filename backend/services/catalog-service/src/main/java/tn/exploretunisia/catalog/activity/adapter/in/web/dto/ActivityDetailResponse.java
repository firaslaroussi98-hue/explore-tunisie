package tn.exploretunisia.catalog.activity.adapter.in.web.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import tn.exploretunisia.catalog.activity.domain.ActivityStatus;
import tn.exploretunisia.catalog.activity.domain.ActivityText;
import tn.exploretunisia.catalog.activity.domain.CancellationPolicy;
import tn.exploretunisia.catalog.activity.domain.LanguageCode;
import tn.exploretunisia.catalog.activity.domain.PickupPlace;
import tn.exploretunisia.catalog.activity.domain.TextLanguage;
import tn.exploretunisia.catalog.activity.domain.Trip;
import tn.exploretunisia.catalog.rating.domain.Rating;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The approved version of an activity, public.
 *
 * @param title in the original language; booking-service keeps it with a session
 * @param texts only the languages the provider wrote; the page falls back to the original
 * @param trip only when it has nights
 * @param rating of published reviews; empty without any
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ActivityDetailResponse(
        UUID id,
        UUID providerId,
        String providerName,
        String slug,
        String title,
        ActivityStatus status,
        TextLanguage originalLanguage,
        Map<TextLanguage, ActivityText> texts,
        UUID categoryId,
        UUID destinationId,
        int durationMinutes,
        int minParticipants,
        int maxParticipants,
        long priceAmount,
        String priceCurrency,
        BigDecimal latitude,
        BigDecimal longitude,
        CancellationPolicy cancellationPolicy,
        Set<LanguageCode> languages,
        Set<String> tags,
        Instant publishedAt,
        List<PhotoResponse> photos,
        Rating rating,
        Trip trip,
        Integer bookingNoticeHours,
        List<PickupPlace> pickup
) {
}
