package tn.exploretunisia.payment.earnings.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Whose booking it was, and for when.
 *
 * @param referral the hotel that brought it; empty when none did
 */
public record Sale(UUID providerId, UUID scheduleId, Instant startAt, Referral referral) {

    public Sale(UUID providerId, UUID scheduleId, Instant startAt) {
        this(providerId, scheduleId, startAt, null);
    }

    public Sale {
        Objects.requireNonNull(providerId, "providerId");
        Objects.requireNonNull(scheduleId, "scheduleId");
        Objects.requireNonNull(startAt, "startAt");
    }
}
