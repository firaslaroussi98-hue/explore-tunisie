package tn.exploretunisia.assistant.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class WhenTest {

    /** A Wednesday. */
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 30);

    @ParameterizedTest
    @CsvSource({"today,2026-12-30", "tomorrow,2026-12-31", "saturday,2027-01-02", "weekend,2027-01-02", "wednesday,2027-01-06",
            "15 january,2027-01-15", "31 december,2026-12-31", "30 december,2026-12-30", "05 january,2027-01-05"})
    void theCalendarIsOurs(String word, LocalDate expected) {
        assertThat(When.from(word, TODAY)).contains(expected);
    }

    @ParameterizedTest
    @ValueSource(strings = {"none", "31 june", "0 may", "99 may", "someday", "3 maybe", "1/1", " "})
    void noDayAndADayThatDoesNotExist(String word) {
        assertThat(When.from(word, TODAY)).isEmpty();
    }

    @Test
    void onAWeekendTheWeekendIsNow() {
        assertThat(When.from("weekend", LocalDate.of(2027, 1, 3))).contains(LocalDate.of(2027, 1, 3));
        assertThat(When.from(null, TODAY)).isEmpty();
    }

    @ParameterizedTest
    @CsvSource({"n7eb nemchi nhar la7ad,sunday", "nhar el jem3a fi douz,friday", "خرجة نهار الخميس,thursday", "رحلة يوم الأحد,sunday", "nhar larb3a,wednesday"})
    void daysInDialectAreReadByOurselves(String message, String day) {
        assertThat(When.written(message)).contains(day);
    }

    @ParameterizedTest
    @ValueSource(strings = {"arb3a 3bed", "el jem3a el jeya", "nhar", "", "nhar mezyen"})
    void aNumberAndAWeekAreNoDay(String message) {
        assertThat(When.written(message)).isEmpty();
    }
}
