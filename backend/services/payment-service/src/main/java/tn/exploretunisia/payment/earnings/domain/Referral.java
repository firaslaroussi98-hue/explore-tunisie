package tn.exploretunisia.payment.earnings.domain;

import java.util.Objects;
import java.util.UUID;

/**
 * The hotel whose link brought a booking.
 *
 * @param activityTitle as it was when it was booked; may be missing
 */
public record Referral(UUID partnerId, UUID activityId, String activityTitle) {

    public Referral {
        Objects.requireNonNull(partnerId, "partnerId");
        Objects.requireNonNull(activityId, "activityId");
    }
}
