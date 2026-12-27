package tn.exploretunisia.identity.account.application;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.Period;
import java.time.ZoneId;

/** How long what has ended can be restored before its personal details are erased. */
@Component
class ArchivePeriod {

    private static final ZoneId TUNIS = ZoneId.of("Africa/Tunis");

    private final Period keepFor;

    ArchivePeriod(@Value("${etx.archive.keep-for}") Period keepFor) {
        if (keepFor.isNegative() || keepFor.isZero()) {
            throw new IllegalStateException("ARCHIVE_KEEP_FOR must be a positive period such as P1Y");
        }
        this.keepFor = keepFor;
    }

    Instant until(Instant end) {
        return end.atZone(TUNIS).plus(keepFor).toInstant();
    }

    /** What ended before this moment has been kept long enough. */
    Instant endedBefore(Instant now) {
        return now.atZone(TUNIS).minus(keepFor).toInstant();
    }
}
