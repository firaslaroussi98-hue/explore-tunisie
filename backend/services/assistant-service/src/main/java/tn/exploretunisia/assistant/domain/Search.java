package tn.exploretunisia.assistant.domain;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * The filters of our normal search. What is null was not said.
 *
 * @param words    search words, always from the message or from our own list
 * @param maxPrice millimes for each person
 */
public record Search(String region, String destination, String category, String words, Integer people, Long maxPrice, LocalDate date) {

    private static final int LARGEST_GROUP = 50;
    private static final int HIGHEST_PRICE = 9_999;
    /** The whole country is no filter, and a landscape is no name: as a search word it would hide everything that does not write it. */
    private static final Set<String> NO_NAME = Set.of("tunisie", "tunisia", "tunesien", "tunisian", "tounes", "tounis", "تونس", "desert", "sahara", "sahra", "sa7ra", "صحراء",
            "mer", "sea", "bhar", "b7ar", "ba7r", "بحر", "plage", "beach", "chatt", "شاطي", "montagne", "montagnes", "mountain", "mountains", "jbal", "jebel", "جبل", "جبال");

    /** @return empty when nothing was understood: then it is no search */
    public static Optional<Search> from(Sorted sorted, String message, List<Place> places, LocalDate today) {
        Place place = PlaceFinder.in(message, sorted.place(), places).orElse(null);
        Theme theme = Theme.of(sorted.theme()).filter(one -> one.fits(message)).orElse(null);
        String words = Stream.of(theme == null ? null : theme.word(), place == null ? unknownPlace(sorted.place(), message) : null)
                .filter(one -> one != null).collect(Collectors.joining(" "));
        Search search = new Search(place != null && place.kind() == Place.Kind.REGION ? place.slug() : null,
                place != null && place.kind() == Place.Kind.DESTINATION ? place.slug() : null,
                theme == null ? null : theme.category(), words.isEmpty() ? null : words,
                sorted.people() > 0 && sorted.people() <= LARGEST_GROUP && !isOnlyALetter(sorted.people(), message) ? sorted.people() : null,
                sorted.maxPrice() > 0 && sorted.maxPrice() <= HIGHEST_PRICE && !isInEuros(message) ? sorted.maxPrice() * 1000L : null,
                When.from(When.written(message).orElse(sorted.when()), today).orElse(null));
        return search.equals(new Search(null, null, null, null, null, null, null)) ? Optional.empty() : Optional.of(search);
    }

    /** Our prices are in dinars, so a number of euros would be the wrong limit. */
    private static boolean isInEuros(String message) {
        return message.contains("€") || PlaceFinder.words(message).stream().anyMatch(word -> word.matches("\\d*(euros?|eur|يورو|اورو)"));
    }

    /** In dialect 3, 7 and 9 are letters: "3la" is not three people. */
    private static boolean isOnlyALetter(int number, String message) {
        List<String> words = PlaceFinder.words(message);
        String digits = String.valueOf(number);
        return words.stream().anyMatch(word -> word.contains(digits)) && words.stream().noneMatch(word -> word.matches("x?" + digits + "(p|pers.*|people|pax|ad.*|ami.*|enf.*|kids|شخص|اشخاص)?"));
    }

    /** A place that the site does not have is searched as a word, but only when the visitor wrote it. */
    private static String unknownPlace(String place, String message) {
        List<String> words = place == null || place.length() > 40 || place.equals("none") ? List.of() : PlaceFinder.words(place);
        boolean written = !words.isEmpty() && PlaceFinder.words(message).containsAll(words);
        return written && words.stream().noneMatch(NO_NAME::contains) ? place.strip() : null;
    }
}
