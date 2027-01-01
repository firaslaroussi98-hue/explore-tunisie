package tn.exploretunisia.assistant.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import tn.exploretunisia.assistant.domain.Place.Kind;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class PlaceFinderTest {

    private static final List<Place> PLACES = List.of(
            new Place(Kind.REGION, "tunis", List.of("Tunis et ses environs", "Tunis", "تونس")),
            new Place(Kind.DESTINATION, "el-haouaria", List.of("El Haouaria", "الهوارية")),
            new Place(Kind.DESTINATION, "sidi-bou-said", List.of("Sidi Bou Saïd", "سيدي بوسعيد")),
            new Place(Kind.DESTINATION, "tozeur", List.of("Tozeur", "توزر")),
            new Place(Kind.DESTINATION, "djerba", List.of("Djerba", "جربة")),
            new Place(Kind.REGION, "djerba-sud-est", List.of("Djerba et le Sud-Est", "Djerba")),
            new Place(Kind.DESTINATION, "kairouan", List.of("Kairouan", "القيروان")));

    @ParameterizedTest
    @CsvSource({"Une sortie en bateau à El Haouaria, el-haouaria", "dawra fel flouka fi haouaria, el-haouaria", "أريد الغوص في الهوارية, el-haouaria",
            "sidi bou said demain, sidi-bou-said", "nheb nemchi lel sa7ra fi touzeur, tozeur", "رحلة لتوزر, tozeur", "نحب نمشي للقيروان, kairouan",
            "el medina mta3 tounes, tunis", "المدينة العتيقة بتونس, tunis", "Jerba avec des enfants, djerba", "جولة في جربة, djerba"})
    void findsAPlaceAsPeopleWriteIt(String text, String slug) {
        assertThat(PlaceFinder.in(text, PLACES)).map(Place::slug).contains(slug);
    }

    @ParameterizedTest
    @CsvSource({"Une randonnée à Tabarka", "que faire en Tunisie", "a sidi in the medina", "ماذا أفعل غدا", "!!", "toner"})
    void guessesNothing(String text) {
        assertThat(PlaceFinder.in(text, PLACES)).isEmpty();
    }

    @Test
    void anExactNameWinsOverASimilarOne() {
        List<Place> alike = List.of(new Place(Kind.DESTINATION, "kelibia", List.of("Kelibia")), new Place(Kind.DESTINATION, "kelibio", List.of("Kelibio")));
        assertThat(PlaceFinder.in("a beach in Kelibio", alike)).map(Place::slug).contains("kelibio");
    }
}
