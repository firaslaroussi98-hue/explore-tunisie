package tn.exploretunisia.review.review.adapter.in.web.dto;

import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneId;

final class Months {

    private static final ZoneId TUNISIA = ZoneId.of("Africa/Tunis");

    private Months() {
    }

    static String of(Instant instant) {
        return instant == null ? null : YearMonth.from(instant.atZone(TUNISIA)).toString();
    }
}
