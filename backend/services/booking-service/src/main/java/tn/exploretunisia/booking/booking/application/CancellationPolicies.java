package tn.exploretunisia.booking.booking.application;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tn.exploretunisia.booking.booking.domain.CancellationTerms;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** The rules behind the names of the policies, for new bookings. A wrong setting stops the start of the service. */
@Component
public class CancellationPolicies {

    /** An activity from before the policies: nobody showed a rule, so everything comes back. */
    private static final CancellationTerms NONE = CancellationTerms.parse("0h:100");

    private final Map<String, CancellationTerms> terms;

    CancellationPolicies(@Value("${etx.booking.cancellation.flexible}") String flexible,
                         @Value("${etx.booking.cancellation.moderate}") String moderate,
                         @Value("${etx.booking.cancellation.strict}") String strict,
                         @Value("${etx.booking.cancellation.trip}") String trip) {
        Map<String, CancellationTerms> byName = new LinkedHashMap<>();
        byName.put("FLEXIBLE", CancellationTerms.parse(flexible));
        byName.put("MODERATE", CancellationTerms.parse(moderate));
        byName.put("STRICT", CancellationTerms.parse(strict));
        byName.put("TRIP", CancellationTerms.parse(trip));
        terms = Collections.unmodifiableMap(byName);
    }

    /** The mildest first, then the one that is only for trips with nights. */
    public Map<String, CancellationTerms> all() {
        return terms;
    }

    CancellationTerms of(String policy) {
        if (policy == null) {
            return NONE;
        }
        CancellationTerms found = terms.get(policy);
        if (found == null) {
            throw new IllegalStateException("Unknown cancellation policy " + policy);
        }
        return found;
    }
}
