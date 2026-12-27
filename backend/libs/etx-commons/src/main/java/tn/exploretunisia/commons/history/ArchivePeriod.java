package tn.exploretunisia.commons.history;

import java.time.Instant;
import java.time.Period;
import java.time.ZoneId;

/** How long what a person ended can be restored before its personal details are erased (ADR-0026). */
public class ArchivePeriod {

    private static final ZoneId TUNISIA = ZoneId.of("Africa/Tunis");

    private final Period keepFor;

    public ArchivePeriod(Period keepFor) {
        if (keepFor.isNegative() || keepFor.isZero()) {
            throw new IllegalStateException("ARCHIVE_KEEP_FOR must be a positive period such as P1Y");
        }
        this.keepFor = keepFor;
    }

    public Instant until(Instant end) {
        return end.atZone(TUNISIA).plus(keepFor).toInstant();
    }

    /** What ended before this moment has been kept long enough. */
    public Instant endedBefore(Instant now) {
        return now.atZone(TUNISIA).minus(keepFor).toInstant();
    }
}
