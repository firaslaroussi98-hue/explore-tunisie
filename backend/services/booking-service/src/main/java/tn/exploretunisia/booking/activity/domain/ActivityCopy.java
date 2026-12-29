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

    /** @param length of the date: one that was opened before the nights changed is no longer what the page describes */
    public boolean isBookable(Duration length) {
        return "PUBLISHED".equals(status) && !providerAway && fits(length);
    }

    /** The same rule as in catalog-service: the nights and less than a day more or less. */
    private boolean fits(Duration length) {
        Duration rest = length.minusDays(nights);
        return (nights == 0 ? rest : rest.abs()).compareTo(Duration.ofDays(1)) < 0;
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
