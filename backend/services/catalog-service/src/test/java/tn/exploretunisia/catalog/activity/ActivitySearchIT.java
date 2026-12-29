package tn.exploretunisia.catalog.activity;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import tn.exploretunisia.catalog.activity.application.ActivityEditor;
import tn.exploretunisia.catalog.activity.application.ActivityModeration;
import tn.exploretunisia.catalog.activity.application.ActivitySearchFilter;
import tn.exploretunisia.catalog.activity.application.ActivityService;
import tn.exploretunisia.catalog.activity.domain.ActivityContent;
import tn.exploretunisia.catalog.activity.domain.ActivityText;
import tn.exploretunisia.catalog.activity.domain.CancellationPolicy;
import tn.exploretunisia.catalog.activity.domain.LanguageCode;
import tn.exploretunisia.catalog.activity.domain.TextLanguage;
import tn.exploretunisia.catalog.rating.adapter.in.messaging.ReviewEventConsumer;
import tn.exploretunisia.catalog.rating.domain.Rating;
import tn.exploretunisia.catalog.session.adapter.in.messaging.SessionEventConsumer;
import tn.exploretunisia.testsupport.TestInfrastructure;

import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Every test has its own provider, so activities of other tests do not matter. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Tag("integration")
class ActivitySearchIT {

    private static final UUID BOATS = UUID.fromString("11111111-0000-0000-0000-000000000001");
    private static final UUID WATER = UUID.fromString("11111111-0000-0000-0000-000000000002");
    private static final UUID HIKING = UUID.fromString("11111111-0000-0000-0000-000000000003");
    private static final UUID HAOUARIA = UUID.fromString("22222222-0000-0000-0000-000000000001");
    private static final ZoneId TUNISIA = ZoneId.of("Africa/Tunis");

    @DynamicPropertySource
    static void infrastructure(DynamicPropertyRegistry registry) {
        TestInfrastructure.postgres(registry);
        TestInfrastructure.kafka(registry);
    }

    @Autowired
    private ActivityService site;
    @Autowired
    private ActivityEditor editor;
    @Autowired
    private ActivityModeration moderation;
    @Autowired
    private SessionEventConsumer sessions;
    @Autowired
    private ReviewEventConsumer reviews;
    @Autowired
    private KafkaTemplate<String, String> kafka;
    @Autowired
    private JdbcClient jdbc;
    @Autowired
    private MockMvc http;

    private final UUID provider = UUID.randomUUID();
    private UUID kayak;
    private UUID diving;
    private UUID walk;

    @BeforeEach
    void threeActivities() {
        kayak = publish(WATER, 120, 8, 45_000, Set.of(LanguageCode.FR, LanguageCode.AR), Map.of(
                TextLanguage.FR, text("Kayak vers les grottes", "Une sortie calme le long de la côte",
                        "Nous pagayons jusqu’à la plage, puis nous nageons dans l'eau claire."),
                TextLanguage.AR, text("رحلة بالكاياك إلى الكهوف", "نزهة هادئة على الشاطئ", "نجدّف معًا ثم نسبح.")));
        diving = publish(BOATS, 240, 4, 120_000, Set.of(LanguageCode.EN), Map.of(
                TextLanguage.FR, text("Plongée à Zembra", "Deux plongées en bateau", "Pour plongeurs confirmés."),
                TextLanguage.EN, text("Diving near Zembra", "Two dives from a boat", "For certified divers.")));
        walk = publish(HIKING, 300, 15, 30_000, Set.of(LanguageCode.FR), Map.of(
                TextLanguage.FR, text("Randonnée au Cap Bon", "Le sentier du phare", "On voit la mer partout.")));
    }

    @AfterEach
    void signOut() {
        SecurityContextHolder.clearContext();
    }

    @ParameterizedTest
    @CsvSource({
            "kayak, kayak", "KAYAK, kayak", "grotte, kayak", "cote, kayak", "kay, kayak", "eau plage, kayak",
            "plongee, diving", "Plongée, diving", "dive, diving", "diver zembra, diving",
            "randonnee, walk", "randonnées, walk", "sentier du phare, walk", "hiking, walk", "nature, walk",
            "كاياك, kayak", "الكاياك, kayak", "كهوف, kayak", "رحله, kayak", "الي الكهوف, kayak", "نجدف, kayak",
    })
    void findsWordsInThreeLanguagesWithoutAccents(String words, String expected) {
        assertThat(found(words)).containsExactly(named(expected));
    }

    @ParameterizedTest
    @CsvSource({
            "kayk, kayak", "kayac, kayak", "grote, kayak", "plonjée, diving", "zembera, diving",
            "randonee, walk", "randnonee phare, walk", "الكايك, kayak",
    })
    void toleratesSmallMistakes(String words, String expected) {
        assertThat(found(words)).containsExactly(named(expected));
    }

    @ParameterizedTest
    @ValueSource(strings = {"parapente", "plate", "kayak phare", "desert", "صحراء"})
    void findsNothingRatherThanSomethingElse(String words) {
        assertThat(found(words)).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "  ", "!!", "'", "\\", ":*", "a & b | !c", "½ (", "%' OR 1=1 --", "le la the", "\0", "\u0640", "\u0640\u0640\u0640",
            "\u0651", "\u0670", "\u0301", "\u064B"})
    void strangeInputNeverFails(String words) {
        found(words);
    }

    @ParameterizedTest
    @ValueSource(strings = {"kayak \u064B", "\u0640 kayak", "le kayak", "the kayak"})
    void ignoresWordsThatSayNothing(String words) {
        assertThat(found(words)).containsExactly(kayak);
    }

    /** "été" is also "been" in French, so it is ignored next to other words, but not alone. */
    @Test
    void aWordAloneIsNeverIgnored() {
        assertThat(found("été")).isEmpty();
        assertThat(found("not")).isEmpty();
        UUID summer = publish(BOATS, 60, 8, 10_000, Set.of(LanguageCode.FR), Map.of(TextLanguage.FR,
                text("Une soirée d'été", "Au départ du port", "Sur le bateau.")));
        assertThat(found("été")).containsExactly(summer);
    }

    @Test
    void theNameOfThePlaceFindsEverythingThere() {
        assertThat(found("haouaria")).containsExactlyInAnyOrder(kayak, diving, walk);
        assertThat(found("الهوارية")).containsExactlyInAnyOrder(kayak, diving, walk);
    }

    @Test
    void aWordInTheTitleComesFirst() {
        UUID other = publish(BOATS, 60, 8, 10_000, Set.of(LanguageCode.FR), Map.of(TextLanguage.FR,
                text("Sortie en mer", "Au départ du port", "Le bateau passe là où l'on fait du kayak.")));
        assertThat(found("kayak")).containsExactly(kayak, other);
        assertThat(found(null)).as("without words, the newest first").startsWith(other);
    }

    @Test
    void everyFilterNarrowsTheResult() {
        assertThat(matching(filter(WATER, null, null, null, null, null, null, null))).containsExactly(kayak);
        assertThat(matching(filter(null, 45_000L, null, null, null, null, null, null))).containsExactly(diving, kayak);
        assertThat(matching(filter(null, null, 45_000L, null, null, null, null, null))).containsExactly(walk, kayak);
        assertThat(matching(filter(null, null, null, 240, null, null, null, null))).containsExactly(walk, diving);
        assertThat(matching(filter(null, null, null, null, 240, null, null, null))).containsExactly(diving, kayak);
        assertThat(matching(filter(null, null, null, null, null, 8, null, null))).containsExactly(walk, kayak);
        assertThat(matching(filter(null, null, null, null, null, null, LanguageCode.AR, null))).containsExactly(kayak);
        assertThat(matching(new ActivitySearchFilter(null, null, UUID.randomUUID(), provider, null, null, null, null,
                null, null, null, null, null, null))).isEmpty();
    }

    @Test
    void aDateFindsFreePlacesOfThatDayInTunisia() {
        LocalDate day = LocalDate.now(TUNISIA).plusDays(10);
        UUID session = UUID.randomUUID();
        assertThat(onDay(day, null)).isEmpty();

        // 00:30 in Tunis is still the day before in UTC.
        sessions.onAvailabilityChanged(event(session, 1, kayak, day.atTime(0, 30).atZone(TUNISIA).toInstant(), "OPEN", 3));
        assertThat(onDay(day, null)).containsExactly(kayak);
        assertThat(onDay(day.minusDays(1), null)).isEmpty();
        assertThat(onDay(day.plusDays(1), null)).isEmpty();
        assertThat(onDay(day, 3)).containsExactly(kayak);
        assertThat(onDay(day, 4)).isEmpty();

        Instant start = day.atTime(9, 0).atZone(TUNISIA).toInstant();
        sessions.onAvailabilityChanged(event(session, 3, kayak, start, "OPEN", 0));
        sessions.onAvailabilityChanged(event(session, 2, kayak, start, "OPEN", 2));
        assertThat(onDay(day, null)).as("an older event does not undo a newer one").isEmpty();
        sessions.onAvailabilityChanged(event(session, 4, kayak, start, "CANCELLED", 3));
        assertThat(onDay(day, null)).isEmpty();
    }

    @Test
    void aSessionThatHasStartedIsNoLongerFree() {
        Instant now = Instant.now();
        sessions.onAvailabilityChanged(event(UUID.randomUUID(), 1, kayak, now.minusSeconds(60), "OPEN", 3));
        assertThat(onDay(now.minusSeconds(60).atZone(TUNISIA).toLocalDate(), null)).isEmpty();
    }

    @Test
    void aSessionWithMorePlacesThanTheApprovedGroupIsNotOverfilled() {
        LocalDate day = LocalDate.now(TUNISIA).plusDays(4);
        int largest = jdbc.sql("SELECT max_participants FROM activity WHERE id = ?").param(kayak).query(Integer.class).single();
        // The session was opened with twice as many places, before staff approved a smaller group.
        String full = event(UUID.randomUUID(), 1, kayak, day.atTime(9, 0).atZone(TUNISIA).toInstant(), "OPEN", largest)
                .replace("\"capacity\":8", "\"capacity\":" + 2 * largest);
        sessions.onAvailabilityChanged(full);
        assertThat(onDay(day, null)).isEmpty();
    }

    @Test
    void aDayIsNotFreeOnceBookingHasClosed() {
        LocalDate day = LocalDate.now(TUNISIA).plusDays(2);
        Instant start = day.atTime(9, 0).atZone(TUNISIA).toInstant();
        UUID session = UUID.randomUUID();
        String open = event(session, 1, kayak, start, "OPEN", 3);
        sessions.onAvailabilityChanged(open);
        assertThat(onDay(day, null)).containsExactly(kayak);
        sessions.onAvailabilityChanged(event(session, 2, kayak, start, "OPEN", 3).replace("\"startAt\"",
                "\"bookingClosesAt\":\"" + Instant.now().minusSeconds(1) + "\",\"startAt\""));
        assertThat(onDay(day, null)).isEmpty();
    }

    @Test
    void availabilityArrivesThroughKafkaAndIncompleteEventsFail() {
        LocalDate day = LocalDate.now(TUNISIA).plusDays(20);
        UUID session = UUID.randomUUID();
        kafka.send("booking.availability.v1", session.toString(),
                event(session, 0, walk, day.atTime(9, 0).atZone(TUNISIA).toInstant(), "OPEN", 1));
        await().atMost(Duration.ofSeconds(30)).until(() -> onDay(day, null).equals(List.of(walk)));

        String incomplete = event(session, 1, walk, Instant.now(), "OPEN", 1).replace("remaining", "rest");
        assertThatThrownBy(() -> sessions.onAvailabilityChanged(incomplete))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void aRatingCountsOnlyPublishedReviewsInTheirLatestState() {
        assertThat(ratingOf(kayak)).as("without reviews there is none").isNull();
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();

        reviews.onReviewChanged(review(first, 0, kayak, 5, "PENDING"));
        assertThat(ratingOf(kayak)).isNull();
        String approved = review(first, 1, kayak, 5, "APPROVED");
        reviews.onReviewChanged(approved);
        reviews.onReviewChanged(approved);
        reviews.onReviewChanged(review(second, 1, kayak, 4, "APPROVED"));
        reviews.onReviewChanged(review(UUID.randomUUID(), 1, kayak, 4, "APPROVED"));
        assertThat(ratingOf(kayak)).isEqualTo(new Rating(4.33, 3));
        assertThat(site.getPublic(kayak).rating()).isEqualTo(new Rating(4.33, 3));
        assertThat(ratingOf(diving)).as("another activity").isNull();

        reviews.onReviewChanged(review(second, 3, kayak, null, "DELETED"));
        reviews.onReviewChanged(review(second, 2, kayak, 4, "APPROVED"));
        assertThat(ratingOf(kayak)).as("an older event brings nothing back").isEqualTo(new Rating(4.5, 2));
    }

    @Test
    void reviewsArriveThroughKafkaAndIncompleteEventsFail() {
        UUID review = UUID.randomUUID();
        kafka.send("review.review.v1", review.toString(), review(review, 1, walk, 3, "APPROVED"));
        await().atMost(Duration.ofSeconds(30)).until(() -> new Rating(3, 1).equals(ratingOf(walk)));

        assertThatThrownBy(() -> reviews.onReviewChanged(review(review, 2, walk, null, "APPROVED")))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void theNearestComesFirstAndTheMapHasTheSame() throws Exception {
        // El Haouaria is at 37.0489, 11.0172. Kelibia lies about 24 km to the south, Tunis about 80 km to the west.
        jdbc.sql("UPDATE activity SET latitude = 36.8475, longitude = 11.0939 WHERE id = ?").param(kayak).update();
        jdbc.sql("UPDATE activity SET latitude = 36.8065, longitude = 10.1815 WHERE id = ?").param(diving).update();
        String mine = "/api/v1/activities?providerId=" + provider;
        http.perform(around(mine, "36.85,11.09")).andExpect(status().isOk()).andExpect(jsonPath("$.items.length()").value(2))
                .andExpect(jsonPath("$.items[0].id").value(kayak.toString())).andExpect(jsonPath("$.items[0].distanceKm").value(0))
                .andExpect(jsonPath("$.items[1].id").value(walk.toString())).andExpect(jsonPath("$.items[1].distanceKm").value(23));
        http.perform(around(mine + "&withinKm=100", "36.85,11.09")).andExpect(jsonPath("$.items[2].id").value(diving.toString()))
                .andExpect(jsonPath("$.items[2].distanceKm").value(81));
        http.perform(around(mine + "&withinKm=100&q=zembra", "36.85,11.09")).andExpect(jsonPath("$.items.length()").value(1));
        http.perform(get(mine)).andExpect(jsonPath("$.items[0].distanceKm").doesNotExist());

        http.perform(get("/api/v1/activities/positions").param("providerId", provider.toString())).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[?(@.id == '" + kayak + "')].latitude").value(36.8475))
                .andExpect(jsonPath("$[?(@.id == '" + kayak + "')].ofPlace").isEmpty())
                .andExpect(jsonPath("$[?(@.id == '" + walk + "')].ofPlace").value(true));
        http.perform(around(mine.replace("activities?", "activities/positions?"), "36.85,11.09")).andExpect(jsonPath("$.length()").value(2));
        // Nobody can send more precisely where they are, or half of it.
        for (String wrong : List.of("36.851,11.09", "36.85", "91,11", "90.5,11", "36.85,181", "36.85,11.09,3", "here", "36.85, 11.09")) {
            http.perform(around(mine, wrong)).andExpect(status().isBadRequest());
        }
        http.perform(around(mine + "&withinKm=1001", "36.85,11.09")).andExpect(status().isBadRequest());
    }

    private static org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder around(String address, String position) {
        return get(URI.create(address)).header("X-Visitor-Position", position);
    }

    @Test
    void theNameOfTheRegionFindsEverythingThere() {
        assertThat(found("cap bon")).contains(kayak, diving, walk);
        assertThat(found("cap bon kayak")).containsExactly(kayak);
    }

    @Test
    void theAddressIsChecked() throws Exception {
        http.perform(get("/api/v1/activities").param("providerId", provider.toString()).param("q", "kayak")
                        .param("people", "2").param("maxDuration", "180").param("language", "FR"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.items[0].id").value(kayak.toString()))
                .andExpect(jsonPath("$.items.length()").value(1));
        for (String wrong : List.of("people=0", "minPrice=-1", "date=tomorrow", "date=%2B300000-01-01", "date=%2B999999999-12-31", "language=XX", "q=" + "x".repeat(101))) {
            http.perform(get(URI.create("/api/v1/activities?" + wrong))).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").exists());
        }
        http.perform(get("/api/v1/activities").param("page", "2000000000").param("size", "100"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.items.length()").value(0));
    }

    @Test
    void aPageAfterTheLastOneStillTellsHowManyThereAre() throws Exception {
        for (String word : List.of("kayak", "kayac")) {
            http.perform(get("/api/v1/activities").param("providerId", provider.toString()).param("q", word)
                            .param("people", "2").param("maxDuration", "180").param("language", "FR").param("page", "7"))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.items.length()").value(0))
                    .andExpect(jsonPath("$.totalElements").value(1));
        }
    }

    private UUID publish(UUID category, int minutes, int people, long price, Set<LanguageCode> spoken,
                         Map<TextLanguage, ActivityText> texts) {
        ActivitySamples.signIn(UUID.randomUUID(), provider);
        var draft = editor.create(ActivitySamples.emptyDraft());
        var content = new ActivityContent(category, HAOUARIA, minutes, 1, people, price, null, null,
                CancellationPolicy.FLEXIBLE, spoken, Set.of(), TextLanguage.FR, texts,
                List.of(ActivitySamples.photo(jdbc, draft.id())), null, null, null);
        var sent = editor.submit(draft.id(), editor.save(draft.id(), draft.version(), content).version());
        ActivitySamples.signIn(UUID.randomUUID(), null);
        moderation.approve(draft.id(), sent.version());
        return draft.id();
    }

    private static ActivityText text(String title, String summary, String description) {
        return new ActivityText(title, summary, description, "Le port", null, null, null, null, null);
    }

    private UUID named(String name) {
        return Map.of("kayak", kayak, "diving", diving, "walk", walk).get(name);
    }

    private ActivitySearchFilter filter(UUID category, Long minPrice, Long maxPrice, Integer minDuration,
                                        Integer maxDuration, Integer people, LanguageCode language, String text) {
        return new ActivitySearchFilter(category, null, HAOUARIA, provider, minPrice, maxPrice, minDuration, maxDuration,
                people, language, null, text, null, null);
    }

    private List<UUID> found(String words) {
        return matching(filter(null, null, null, null, null, null, null, words));
    }

    private List<UUID> onDay(LocalDate day, Integer people) {
        return matching(new ActivitySearchFilter(null, null, null, provider, null, null, null, null, people, null, day, null, null, null));
    }

    private List<UUID> matching(ActivitySearchFilter filter) {
        return site.searchPublic(filter, 0, 100).items().stream().map(item -> item.id()).toList();
    }

    private Rating ratingOf(UUID activity) {
        return site.searchPublic(filter(null, null, null, null, null, null, null, null), 0, 100).items().stream()
                .filter(item -> item.id().equals(activity)).findFirst().orElseThrow().rating();
    }

    private static String review(UUID review, long version, UUID activity, Integer rating, String status) {
        return """
                {"eventId":"%s","eventType":"review.changed.v1","schemaVersion":1,
                 "occurredAt":"2026-12-26T10:00:00Z","aggregateId":"%s","aggregateVersion":%d,
                 "payload":{"reviewId":"%s","activityId":"%s","rating":%s,"status":"%s"}}
                """.formatted(UUID.randomUUID(), review, version, review, activity, rating, status);
    }

    private static String event(UUID session, long version, UUID activity, Instant start, String status, int remaining) {
        return """
                {"eventId":"%s","eventType":"availability.changed.v1","schemaVersion":1,
                 "occurredAt":"2026-12-26T10:00:00Z","aggregateId":"%s","aggregateVersion":%d,
                 "payload":{"sessionId":"%s","activityId":"%s","providerId":"%s","startAt":"%s","endAt":"%s",
                            "status":"%s","capacity":8,"remaining":%d}}
                """.formatted(UUID.randomUUID(), session, version, session, activity, UUID.randomUUID(), start,
                start.plusSeconds(3600), status, remaining);
    }
}
