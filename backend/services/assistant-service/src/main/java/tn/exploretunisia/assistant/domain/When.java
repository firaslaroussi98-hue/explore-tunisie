package tn.exploretunisia.assistant.domain;

import java.time.DateTimeException;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;

/** The day that somebody means. The model only says which word was used; the calendar is ours. */
public final class When {

    private When() {
    }

    /**
     * @param word today, tomorrow, weekend, a day of the week, or date
     * @param day  and month only count for "date"
     * @return empty when no day was named, or one that does not exist
     */
    public static Optional<LocalDate> from(String word, int day, int month, LocalDate today) {
        return switch (word == null ? "" : word) {
            case "today" -> Optional.of(today);
            case "tomorrow" -> Optional.of(today.plusDays(1));
            case "weekend" -> Optional.of(isWeekend(today) ? today : today.with(TemporalAdjusters.next(DayOfWeek.SATURDAY)));
            case "date" -> date(day, month, today);
            default -> Arrays.stream(DayOfWeek.values()).filter(one -> one.name().toLowerCase(Locale.ROOT).equals(word))
                    // Whoever means today says "today".
                    .map(one -> today.with(TemporalAdjusters.next(one))).findFirst();
        };
    }

    private static boolean isWeekend(LocalDate day) {
        return day.getDayOfWeek() == DayOfWeek.SATURDAY || day.getDayOfWeek() == DayOfWeek.SUNDAY;
    }

    /** The next such day: in December "5 January" is next year. */
    private static Optional<LocalDate> date(int day, int month, LocalDate today) {
        for (int year = today.getYear(); year <= today.getYear() + 1; year++) {
            try {
                LocalDate found = LocalDate.of(year, month, day);
                if (!found.isBefore(today)) {
                    return Optional.of(found);
                }
            } catch (DateTimeException ex) {
                // 29 February may exist next year; 31 June never does.
            }
        }
        return Optional.empty();
    }
}
