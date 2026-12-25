package tn.exploretunisia.catalog.activity.application.event;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Payload of {@code activity.published.v1}. Contains only catalog data needed by
 * downstream consumers (notifications, search projection); no personal data.
 */
public record ActivityPublishedPayload(
        UUID activityId,
        UUID providerId,
        String slug,
        String title,
        UUID categoryId,
        UUID destinationId,
        BigDecimal priceAmount,
        String priceCurrency,
        Instant publishedAt
) {
}
