package tn.exploretunisia.assistant.domain;

import java.time.DateTimeException;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.Month;
import java.time.temporal.TemporalAdjusters;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.IntStream;

/** The day that somebody means. The model only says which word was used; the calendar is ours. */
public final class When {

    private static final Pattern DATE = Pattern.compile("\\d{1,2} [a-z]+");
    private static final Set<String> DAY = Set.of("nhar", "nhart", "youm", "نهار", "يوم");
    private static final Map<String, String> DIALECT = Map.ofEntries(
            Map.entry("ethnin", "monday"), Map.entry("thnin", "monday"), Map.entry("letnin", "monday"), Map.entry("اثنين", "monday"),
            Map.entry("thleth", "tuesday"), Map.entry("ethleth", "tuesday"), Map.entry("tleta", "tuesday"), Map.entry("ثلاثاء", "tuesday"),
            Map.entry("larb3a", "wednesday"), Map.entry("arb3a", "wednesday"), Map.entry("erb3a", "wednesday"), Map.entry("اربعاء", "wednesday"),
            Map.entry("khmis", "thursday"), Map.entry("lekhmis", "thursday"), Map.entry("5mis", "thursday"), Map.entry("خميس", "thursday"),
            Map.entry("jem3a", "friday"), Map.entry("jom3a", "friday"), Map.entry("ejjem3a", "friday"), Map.entry("جمعه", "friday"),
            Map.entry("sebt", "saturday"), Map.entry("essebt", "saturday"), Map.entry("esebt", "saturday"), Map.entry("سبت", "saturday"),
            Map.entry("7ad", "sunday"), Map.entry("la7ad", "sunday"), Map.entry("a7ad", "sunday"), Map.entry("l7ad", "sunday"), Map.entry("احد", "sunday"));

    private When() {
    }

    /**
     * @param word today, tomorrow, weekend, a day of the week, or a date like "15 january"
     * @return empty when no day was named, or one that does not exist
     */
    public static Optional<LocalDate> from(String word, LocalDate today) {
        return switch (word == null ? "" : word) {
            case "today" -> Optional.of(today);
            case "tomorrow" -> Optional.of(today.plusDays(1));
            case "weekend" -> Optional.of(isWeekend(today) ? today : today.with(TemporalAdjusters.next(DayOfWeek.SATURDAY)));
            default -> DATE.matcher(word == null ? "" : word).matches() ? date(word.split(" "), today)
                    : Arrays.stream(DayOfWeek.values()).filter(one -> one.name().toLowerCase(Locale.ROOT).equals(word))
                    // Whoever means today says "today".
                    .map(one -> today.with(TemporalAdjusters.next(one))).findFirst();
        };
    }

    /** The day after "nhar" or its Arabic form. The model misses some of these. Alone, some of them are also numbers or "week". */
    static Optional<String> written(String message) {
        List<String> words = PlaceFinder.words(message);
        return IntStream.range(1, words.size()).filter(i -> DAY.contains(words.get(i - 1))).mapToObj(i -> DIALECT.get(words.get(i)))
                .filter(Objects::nonNull).findFirst();
    }

    private static boolean isWeekend(LocalDate day) {
        return day.getDayOfWeek() == DayOfWeek.SATURDAY || day.getDayOfWeek() == DayOfWeek.SUNDAY;
    }

    /** The next such day: in December "5 January" is next year. */
    private static Optional<LocalDate> date(String[] written, LocalDate today) {
        Optional<Month> month = Arrays.stream(Month.values()).filter(one -> one.name().toLowerCase(Locale.ROOT).equals(written[1])).findFirst();
        if (month.isEmpty()) {
            return Optional.empty();
        }
        for (int year = today.getYear(); year <= today.getYear() + 1; year++) {
            try {
                LocalDate found = LocalDate.of(year, month.get(), Integer.parseInt(written[0]));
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
