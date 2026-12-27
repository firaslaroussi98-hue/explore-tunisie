package tn.exploretunisia.booking.activity.domain;

import java.util.UUID;

/**
 * What catalog-service last said about a public activity.
 *
 * @param providerAway suspended, closed, or just closing the account
 */
public record ActivityCopy(UUID activityId, UUID providerId, String status, String title, int durationMinutes,
                           int minParticipants, int maxParticipants, long priceAmount, String priceCurrency,
                           String cancellationPolicy, boolean providerAway) {

    public boolean isBookable() {
        return "PUBLISHED".equals(status) && !providerAway;
    }

    /** Staff approved the price, so a session is never dearer: also not when the approved price fell later. */
    public long priceOf(Long ownPrice) {
        return ownPrice == null ? priceAmount : Math.min(ownPrice, priceAmount);
    }

    /** The same for the largest group, which is often about safety. */
    public int placesLeft(int capacity, int reserved) {
        return Math.max(0, Math.min(capacity, maxParticipants) - reserved);
    }
}
