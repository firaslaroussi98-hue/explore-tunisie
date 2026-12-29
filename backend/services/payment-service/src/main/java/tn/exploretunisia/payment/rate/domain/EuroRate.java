package tn.exploretunisia.payment.rate.domain;

import java.time.Duration;
import java.time.Instant;

/** What a euro costs in millimes. Only to show "about 30 euros" beside a price: everything is paid in dinars. */
public record EuroRate(int millimesPerEuro, Instant enteredAt) {

    /** Afterwards the site shows dinars only. */
    public static final Duration VALID = Duration.ofDays(14);
    private static final int USUAL_CHANGE_PERCENT = 10;

    public Instant validUntil() {
        return enteredAt.plus(VALID);
    }

    /** Probably a typing mistake. */
    public boolean isFarFrom(int other) {
        return Math.abs((long) other - millimesPerEuro) * 100 > (long) millimesPerEuro * USUAL_CHANGE_PERCENT;
    }
}
