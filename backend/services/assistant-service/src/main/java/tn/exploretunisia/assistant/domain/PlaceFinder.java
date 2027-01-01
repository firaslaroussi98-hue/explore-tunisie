package tn.exploretunisia.assistant.domain;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** Finds the place of a message among those of the site, also when it is written as people write: "touzeur", "لتوزر", "el haouaria". */
public final class PlaceFinder {

    /** Too short to forgive a mistake. */
    private static final int LONG_ENOUGH = 5;

    /** How places are written in dialect, when it differs by more than one letter from the names of the site. */
    private static final Map<String, String> DIALECT = Map.of("jerba", "djerba", "9irwan", "kairouan",
            "kairwan", "kairouan", "9afsa", "gafsa", "soussa", "sousse", "5mir", "khmir", "nabel", "nabeul", "binzart", "bizerte");

    /** Also the whole country. Only with one of the words below it is the city. */
    private static final Set<String> COUNTRY_OR_CITY = Set.of("تونس", "tounes", "tounis");
    private static final Set<String> CITY = Set.of("مدينه", "عاصمه", "medina", "mdina", "capitale", "capital", "3asma", "ville", "city");
    /** Regions whose name is an everyday word: "un centre de plongée", "on the coast". */
    private static final Set<String> EVERYDAY = Set.of("centre", "center", "وسط", "ساحل");

    private PlaceFinder() {
    }

    /** The place with the longest name that stands in the text. A destination wins over a region with the same name. */
    public static Optional<Place> in(String text, List<Place> places) {
        return in(text, "", places);
    }

    /** @param understood the place that the model saw in the text; decides when a name is also an everyday word */
    public static Optional<Place> in(String text, String understood, List<Place> places) {
        List<String> all = words(text);
        boolean city = all.stream().anyMatch(CITY::contains);
        List<String> meant = words(understood == null ? "" : understood);
        List<String> words = all.stream().map(word -> COUNTRY_OR_CITY.contains(word) ? city ? "tunis" : "" : word)
                .map(word -> EVERYDAY.contains(word) && !meant.equals(List.of(word)) ? "" : word).toList();
        record Hit(Place place, int length, int mistakes) {
        }
        List<Hit> hits = new ArrayList<>();
        for (Place place : places) {
            for (String name : place.names()) {
                List<String> wanted = words(name);
                int mistakes = wanted.isEmpty() ? -1 : mistakes(words, wanted);
                if (mistakes >= 0) {
                    hits.add(new Hit(place, String.join("", wanted).length(), mistakes));
                }
            }
        }
        return hits.stream().min(Comparator.comparingInt(Hit::mistakes).thenComparing(Hit::length, Comparator.reverseOrder())
                .thenComparing(hit -> hit.place().kind(), Comparator.reverseOrder())).map(Hit::place);
    }

    /** @return the letters that differ, or -1 when the name is not there */
    private static int mistakes(List<String> text, List<String> name) {
        int best = -1;
        for (int start = 0; start + name.size() <= text.size(); start++) {
            int sum = 0;
            for (int i = 0; i < name.size() && sum >= 0; i++) {
                int one = mistakes(text.get(start + i), name.get(i));
                sum = one < 0 ? -1 : sum + one;
            }
            if (sum >= 0 && (best < 0 || sum < best)) {
                best = sum;
            }
        }
        return best;
    }

    private static int mistakes(String written, String name) {
        // "To", "in", "and" are one letter glued to an Arabic word.
        if (written.isEmpty()) {
            return -1;
        }
        if (written.equals(name) || written.length() == name.length() + 1 && "لبوف".indexOf(written.charAt(0)) >= 0 && written.endsWith(name)) {
            return 0;
        }
        if (name.length() < LONG_ENOUGH || Math.abs(written.length() - name.length()) > 1 || written.charAt(0) != name.charAt(0)) {
            return -1;
        }
        return distance(written, name) == 1 ? 1 : -1;
    }

    /** Small letters without accents and vowel signs, without the Arabic article and the letters that are glued to it. */
    static List<String> words(String text) {
        String plain = Normalizer.normalize(text, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT)
                .replace('أ', 'ا').replace('إ', 'ا').replace('آ', 'ا').replace('ٱ', 'ا').replace('ى', 'ي').replace('ة', 'ه');
        return List.of(plain.split("[^\\p{L}\\p{N}]+")).stream().filter(word -> !word.isBlank())
                .filter(word -> !word.equals("el") && !word.equals("al")).map(PlaceFinder::withoutArticle)
                .map(word -> DIALECT.getOrDefault(word, word)).toList();
    }

    private static String withoutArticle(String word) {
        for (String glued : List.of("وبال", "وال", "فال", "بال", "كال", "لل", "ال")) {
            if (word.startsWith(glued) && word.length() > glued.length() + 2) {
                return word.substring(glued.length());
            }
        }
        return word;
    }

    private static int distance(String a, String b) {
        int[] row = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) {
            row[j] = j;
        }
        for (int i = 1; i <= a.length(); i++) {
            int corner = row[0];
            row[0] = i;
            for (int j = 1; j <= b.length(); j++) {
                int above = row[j];
                row[j] = Math.min(Math.min(row[j], row[j - 1]) + 1, corner + (a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1));
                corner = above;
            }
        }
        return row[b.length()];
    }
}
