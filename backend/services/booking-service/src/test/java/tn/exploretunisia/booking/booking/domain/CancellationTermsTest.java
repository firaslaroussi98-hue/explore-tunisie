package tn.exploretunisia.booking.booking.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CancellationTermsTest {

    private static final Instant START = Instant.parse("2027-05-10T08:00:00Z");

    @ParameterizedTest
    @CsvSource({
            "24h:100,           2027-05-09T08:00:00Z, 100000, 2027-05-09T08:00:00Z",
            "24h:100,           2027-05-09T08:00:01Z,      0,",
            "72h:100 24h:50,    2027-05-07T08:00:00Z, 100000, 2027-05-07T08:00:00Z",
            "72h:100 24h:50,    2027-05-07T08:00:01Z,  50000, 2027-05-09T08:00:00Z",
            "72h:100 24h:50,    2027-05-09T08:00:00Z,  50000, 2027-05-09T08:00:00Z",
            "72h:100 24h:50,    2027-05-09T08:00:01Z,      0,",
            "168h:50,           2027-05-03T08:00:00Z,  50000, 2027-05-03T08:00:00Z",
            "168h:50,           2027-05-03T08:00:01Z,      0,",
            "0h:100,            2027-05-10T08:00:00Z, 100000, 2027-05-10T08:00:00Z",
            "0h:100,            2027-05-10T08:00:01Z,      0,"
    })
    void theRefundFollowsTheTimeLeft(String terms, Instant now, long refund, Instant falls) {
        assertThat(CancellationTerms.parse(terms).refund(100_000, START, now)).isEqualTo(refund);
        assertThat(CancellationTerms.parse(terms).refundFalls(START, now)).isEqualTo(falls);
    }

    @Test
    void halfAMillimeCountsForTheTraveler() {
        assertThat(CancellationTerms.parse("24h:50").refund(45_501, START, Instant.EPOCH)).isEqualTo(22_751);
    }

    @Test
    void theyAreReadAsTheyAreWritten() {
        assertThat(CancellationTerms.parse("72h:100 24h:50").toString()).isEqualTo("72h:100 24h:50");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "24", "24h:0", "24h:101", "-1h:50", "24h:50 72h:100", "72h:50 24h:50", "72h:50 24h:100", "x h:5"})
    void termsThatMakeNoSenseAreRefused(String terms) {
        assertThatThrownBy(() -> CancellationTerms.parse(terms)).isInstanceOf(IllegalArgumentException.class);
    }
}
