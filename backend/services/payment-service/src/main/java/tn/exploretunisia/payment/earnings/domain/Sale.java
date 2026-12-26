package tn.exploretunisia.payment.earnings.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/** Whose booking it was, and for when. */
public record Sale(UUID providerId, UUID scheduleId, Instant startAt) {

    public Sale {
        Objects.requireNonNull(providerId, "providerId");
        Objects.requireNonNull(scheduleId, "scheduleId");
        Objects.requireNonNull(startAt, "startAt");
    }
}
