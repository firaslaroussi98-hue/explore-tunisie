package tn.exploretunisia.booking.schedule.domain;

import tn.exploretunisia.commons.error.DomainException;

import java.time.Instant;
import java.util.Map;

public class ScheduleDomainException extends DomainException {

    private final transient Map<String, Object> facts;

    private ScheduleDomainException(String code, String message, Map<String, Object> facts) {
        super(code, message);
        this.facts = facts;
    }

    static ScheduleDomainException tooSoon() {
        return new ScheduleDomainException("SESSION_TOO_SOON", "Bookings for this start would already be closed", Map.of());
    }

    static ScheduleDomainException priceAboveApproved(long approved) {
        return new ScheduleDomainException("SESSION_PRICE_TOO_HIGH",
                "A session costs at most the approved price of its activity", Map.of("priceAmount", approved));
    }

    static ScheduleDomainException aboveGroupSize(int largest) {
        return new ScheduleDomainException("SESSION_TOO_LARGE",
                "A session has at most as many places as the approved group size", Map.of("maxParticipants", largest));
    }

    static ScheduleDomainException belowReserved(int reserved) {
        return new ScheduleDomainException("SESSION_PLACES_TAKEN", "More places are already taken",
                Map.of("reserved", reserved));
    }

    static ScheduleDomainException over() {
        return new ScheduleDomainException("SESSION_OVER", "This session has started or is cancelled", Map.of());
    }

    public static ScheduleDomainException exists(Instant startAt) {
        return new ScheduleDomainException("SESSION_EXISTS", "There is already a session at this time",
                Map.of("startAt", startAt.toString()));
    }

    /** Cancelling it means refunds, which do not exist yet (milestone 7). */
    public static ScheduleDomainException hasBookings() {
        return new ScheduleDomainException("SESSION_HAS_BOOKINGS",
                "A session with confirmed bookings cannot be cancelled yet", Map.of());
    }

    @Override
    public Map<String, Object> facts() {
        return facts;
    }
}
