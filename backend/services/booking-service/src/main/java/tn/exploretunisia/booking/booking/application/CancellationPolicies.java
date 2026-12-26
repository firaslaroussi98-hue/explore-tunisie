package tn.exploretunisia.booking.booking.application;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tn.exploretunisia.booking.booking.domain.CancellationTerms;

import java.util.Map;

/** The rules behind the names of the policies, for new bookings. A wrong setting stops the start of the service. */
@Component
class CancellationPolicies {

    /** An activity from before the policies: nobody showed a rule, so everything comes back. */
    private static final CancellationTerms NONE = CancellationTerms.parse("0h:100");

    private final Map<String, CancellationTerms> terms;

    CancellationPolicies(@Value("${etx.booking.cancellation.flexible}") String flexible,
                         @Value("${etx.booking.cancellation.moderate}") String moderate,
                         @Value("${etx.booking.cancellation.strict}") String strict) {
        terms = Map.of("FLEXIBLE", CancellationTerms.parse(flexible), "MODERATE", CancellationTerms.parse(moderate),
                "STRICT", CancellationTerms.parse(strict));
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
