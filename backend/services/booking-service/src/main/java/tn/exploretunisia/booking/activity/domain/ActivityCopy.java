package tn.exploretunisia.booking.activity.domain;

import java.time.Duration;
import java.util.List;

import java.util.UUID;

/**
 * What catalog-service last said about a public activity.
 *
 * @param providerAway suspended, closed, just closing the account, or without the licence that a trip with nights needs
 * @param noticeHours  booking closes so long before the start; null for the usual time
 */
public record ActivityCopy(UUID activityId, UUID providerId, String status, String title, int durationMinutes,
                           int minParticipants, int maxParticipants, long priceAmount, String priceCurrency,
                           String cancellationPolicy, boolean providerAway, int nights, Integer noticeHours,
                           List<PickupPlace> pickup) {

    public ActivityCopy {
        pickup = pickup == null ? List.of() : List.copyOf(pickup);
    }

    public boolean isBookable() {
        return "PUBLISHED".equals(status) && !providerAway;
    }

    /** A provider may ask for more time than usual, never for less. */
    public Duration closesBefore(Duration usual) {
        return noticeHours == null || usual.toHours() >= noticeHours ? usual : Duration.ofHours(noticeHours);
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
