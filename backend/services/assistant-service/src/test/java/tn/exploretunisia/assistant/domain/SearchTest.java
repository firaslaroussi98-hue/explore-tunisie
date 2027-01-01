package tn.exploretunisia.assistant.domain;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class SearchTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 30);
    private static final List<Place> PLACES = List.of(new Place(Place.Kind.REGION, "cap-bon", List.of("Cap Bon")),
            new Place(Place.Kind.DESTINATION, "el-haouaria", List.of("El Haouaria", "الهوارية")));

    @Test
    void everyFilterIsTranslatedToOurOwnSearch() {
        assertThat(search("Bateau à El Haouaria samedi pour 4, 60 dinars", new Sorted("search", "boat", "El Haouaria", 4, 60, "saturday")))
                .contains(new Search(null, "el-haouaria", "boat-trips", null, 4, 60_000L, LocalDate.of(2027, 1, 2)));
        assertThat(search("cap bon", new Sorted("search", "none", "cap bon", 0, 0, "none")))
                .contains(new Search("cap-bon", null, null, null, null, null, null));
    }

    @Test
    void aPlaceThatTheSiteDoesNotHaveIsSearchedAsAWordOnlyWhenItWasWritten() {
        assertThat(search("desert near Douz", new Sorted("search", "desert", "Douz", 0, 0, "none")).orElseThrow().words()).isEqualTo("desert Douz");
        assertThat(search("something fun", new Sorted("search", "none", "Douz", 0, 0, "none"))).isEmpty();
        assertThat(search("Que faire en Tunisie ?", new Sorted("search", "none", "Tunisie", 0, 0, "none"))).isEmpty();
        assertThat(search("nemchiw lel sa7ra", new Sorted("search", "desert", "sa7ra", 0, 0, "none")).orElseThrow().words()).isEqualTo("desert");
        assertThat(search("x".repeat(60), new Sorted("search", "none", "x".repeat(60), 0, 0, "none"))).isEmpty();
    }

    @Test
    void valuesThatMakeNoSenseAreLeftOut() {
        assertThat(search("boat", new Sorted("search", "boat", "none", 99, -5, "31 february")))
                .contains(new Search(null, null, "boat-trips", null, null, null, null));
        assertThat(search("boat", new Sorted("search", "rocket", "none", 0, 10_000, "none"))).isEmpty();
    }

    @Test
    void aTownAloneIsNeitherCultureNorFood() {
        assertThat(search("شنوة فما في الهوارية؟", new Sorted("search", "food", "الهوارية", 0, 0, "none")).orElseThrow().category()).isNull();
        assertThat(search("ماذا نفعل في الهوارية غدا؟", new Sorted("search", "food", "الهوارية", 0, 0, "tomorrow")).orElseThrow().category()).as("tomorrow is not lunch").isNull();
        assertThat(search("n7eb nekel 7aja bnina", new Sorted("search", "food", "none", 0, 0, "none")).orElseThrow().category()).isEqualTo("cultural");
        assertThat(search("What's on in El Haouaria?", new Sorted("search", "culture", "El Haouaria", 0, 0, "none")).orElseThrow().category()).isNull();
        assertThat(search("أريد زيارة متحف", new Sorted("search", "culture", "none", 0, 0, "none")).orElseThrow().category()).isEqualTo("cultural");
    }

    @Test
    void theDayInDialectWinsOverTheModel() {
        assertThat(search("dawra nhar la7ad", new Sorted("search", "none", "none", 0, 0, "today")).orElseThrow().date()).isEqualTo(LocalDate.of(2027, 1, 3));
    }

    @Test
    void aDigitThatIsALetterIsNoNumberOfPeople() {
        assertThat(search("nlawjou 3la randonnée", new Sorted("search", "hiking", "none", 3, 0, "none")).orElseThrow().people()).isNull();
        assertThat(search("3la dawra, a7na 3", new Sorted("search", "hiking", "none", 3, 0, "none")).orElseThrow().people()).isEqualTo(3);
        assertThat(search("for two", new Sorted("search", "hiking", "none", 2, 0, "none")).orElseThrow().people()).isEqualTo(2);
    }

    private static Optional<Search> search(String message, Sorted sorted) {
        return Search.from(sorted, message, PLACES, TODAY);
    }
}
