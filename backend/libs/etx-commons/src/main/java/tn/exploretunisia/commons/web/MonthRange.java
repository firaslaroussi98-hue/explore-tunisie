package tn.exploretunisia.commons.web;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.OffsetDateTime;
import java.time.YearMonth;
import java.time.ZoneId;

/** Whole months of Tunisia, both included. For statistics. */
public record MonthRange(YearMonth from, YearMonth to) {

    private static final ZoneId TUNISIA = ZoneId.of("Africa/Tunis");
    private static final int MAX = 24;

    /** Refuses a request for anything but one to 24 months. */
    public MonthRange {
        if (from.getYear() < 2000 || from.getYear() > 2100 || to.isBefore(from) || to.isAfter(from.plusMonths(MAX - 1))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Ask for at most " + MAX + " months");
        }
    }

    /** With an offset, as the database driver wants it. */
    public OffsetDateTime start() {
        return from.atDay(1).atStartOfDay(TUNISIA).toOffsetDateTime();
    }

    /** Not included. */
    public OffsetDateTime end() {
        return to.plusMonths(1).atDay(1).atStartOfDay(TUNISIA).toOffsetDateTime();
    }
}
