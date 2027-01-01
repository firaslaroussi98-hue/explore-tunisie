package tn.exploretunisia.assistant.domain;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/** What somebody wants to do, and how our search says it: a category of the site, or a word when there is no category. */
public enum Theme {
    BOAT("boat-trips", null), WATER("water-activities", null), HIKING("hiking", null), CAMPING("camping", null), DESERT(null, "desert"),
    CULTURE("cultural", null), FOOD("cultural", null), WORKSHOP("workshops", null), GUIDED("guided-tours", null), FAMILY("family", null);

    private static final List<String> CULTURE_WORDS = List.of("cultur", "musee", "muse", "medina", "histor", "histoir", "patrimoi", "heritage", "ruin",
            "monument", "mosq", "archeo", "archaeo", "romain", "roman", "amphi", "theat", "concert", "music", "musiq", "festival", "artis", "tradition",
            "mat7af", "mat7ef", "tha9af", "ثقاف", "متحف", "متاحف", "تاريخ", "اثار", "اثري", "عتيق", "تراث", "مسجد", "جامع", "حضار", "مسرح", "موسيق", "مهرجان");

    private final String category;
    private final String word;

    Theme(String category, String word) {
        this.category = category;
        this.word = word;
    }

    /** For a town alone the model likes to add culture, which would hide everything else there. */
    boolean fits(String message) {
        return this != CULTURE || PlaceFinder.words(message).stream().anyMatch(word -> CULTURE_WORDS.stream().anyMatch(word::startsWith));
    }

    public static Optional<Theme> of(String name) {
        return Arrays.stream(values()).filter(one -> one.name().toLowerCase(Locale.ROOT).equals(name)).findFirst();
    }

    public String category() {
        return category;
    }

    public String word() {
        return word;
    }
}
