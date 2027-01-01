package tn.exploretunisia.assistant.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class WhenTest {

    /** A Wednesday. */
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 30);

    @ParameterizedTest
    @CsvSource({"today,0,0,2026-12-30", "tomorrow,0,0,2026-12-31", "saturday,0,0,2027-01-02", "weekend,0,0,2027-01-02", "wednesday,0,0,2027-01-06",
            "date,15,1,2027-01-15", "date,31,12,2026-12-31", "date,30,12,2026-12-30"})
    void theCalendarIsOurs(String word, int day, int month, LocalDate expected) {
        assertThat(When.from(word, day, month, TODAY)).contains(expected);
    }

    @ParameterizedTest
    @CsvSource({"none,0,0", "date,31,6", "date,0,0", "someday,1,1"})
    void noDayAndADayThatDoesNotExist(String word, int day, int month) {
        assertThat(When.from(word, day, month, TODAY)).isEmpty();
    }

    @Test
    void onAWeekendTheWeekendIsNow() {
        assertThat(When.from("weekend", 0, 0, LocalDate.of(2027, 1, 3))).contains(LocalDate.of(2027, 1, 3));
        assertThat(When.from(null, 0, 0, TODAY)).isEmpty();
    }
}
