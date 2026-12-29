package tn.exploretunisia.catalog.activity.domain;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static tn.exploretunisia.catalog.activity.ActivitySamples.content;
import static tn.exploretunisia.catalog.activity.ActivitySamples.emptyDraft;
import static tn.exploretunisia.catalog.activity.ActivitySamples.text;
import static tn.exploretunisia.catalog.activity.ActivitySamples.trip;
import static tn.exploretunisia.catalog.activity.ActivitySamples.tripText;

class ActivityTest {

    private static final Instant NOW = Instant.parse("2026-01-01T10:00:00Z");
    private static final Instant LATER = NOW.plusSeconds(3600);
    private static final UUID PHOTO = UUID.randomUUID();

    private final Activity activity = Activity.createDraft(UUID.randomUUID(), UUID.randomUUID(),
            UUID.randomUUID(), NOW);

    private ActivityRevision approved(String title, Instant when) {
        ActivityRevision revision = ActivityRevision.start(activity.getId(), content(title, PHOTO), when);
        revision.submit(when);
        activity.submitted(when);
        revision.approve(when);
        return revision;
    }

    @Test
    void aFirstVersionGoesThroughReview() {
        assertThat(activity.getStatus()).isEqualTo(ActivityStatus.DRAFT);
        ActivityRevision revision = approved("Boat trip", NOW);
        assertThat(activity.getStatus()).isEqualTo(ActivityStatus.PENDING_REVIEW);
        assertThat(activity.getSlug()).as("the slug is public, and nobody approved the title").doesNotContain("boat");
        assertThat(activity.getTitle()).as("nothing is copied before the approval").isNull();
        activity.publish(revision, List.of("Kayak"), NOW);
        assertThat(activity.getStatus()).isEqualTo(ActivityStatus.PUBLISHED);
        assertThat(activity.getTitle()).isEqualTo("Boat trip");
        assertThat(activity.getSlug()).startsWith("boat-trip-");
        assertThat(activity.getPriceCurrency()).isEqualTo("TND");
    }

    @Test
    void aVersionThatWasNotApprovedCannotBePublished() {
        ActivityRevision revision = ActivityRevision.start(activity.getId(), content("Boat trip", PHOTO), NOW);
        assertThatThrownBy(() -> activity.publish(revision, List.of("Kayak"), NOW)).isInstanceOf(IllegalArgumentException.class);
        revision.submit(NOW);
        activity.submitted(NOW);
        assertThatThrownBy(() -> activity.publish(revision, List.of("Kayak"), NOW)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> revision.edit(content("Changed while staff read it", PHOTO)))
                .isInstanceOf(ActivityDomainException.class);
    }

    @Test
    void aChangeOfAPublishedActivityDoesNotTouchItsStatusOrItsFirstDate() {
        activity.publish(approved("Boat trip", NOW), List.of(), NOW);
        activity.edited(LATER);
        activity.submitted(LATER);
        activity.rejected(LATER);
        assertThat(activity.getStatus()).isEqualTo(ActivityStatus.PUBLISHED);
        assertThat(activity.getTitle()).isEqualTo("Boat trip");
        String slug = activity.getSlug();
        activity.publish(approved("Better boat trip", LATER), List.of(), LATER);
        assertThat(activity.getSlug()).as("links keep working").isEqualTo(slug);
        assertThat(activity.getTitle()).isEqualTo("Better boat trip");
        assertThat(activity.getPublishedAt()).isEqualTo(NOW);
    }

    @Test
    void anApprovedVersionNeverChanges() {
        ActivityRevision revision = approved("Boat trip", NOW);
        assertThatThrownBy(() -> revision.edit(content("Other", PHOTO))).isInstanceOf(ActivityDomainException.class);
        assertThatThrownBy(revision::withdraw).isInstanceOf(ActivityDomainException.class);
        assertThatThrownBy(() -> revision.reject("no", NOW)).isInstanceOf(ActivityDomainException.class);
    }

    @Test
    void anIncompleteVersionCannotBeSent() {
        assertThatThrownBy(() -> ActivityRevision.start(activity.getId(), emptyDraft(), NOW).submit(NOW))
                .isInstanceOf(ActivityDomainException.class);
        assertThatThrownBy(() -> ActivityRevision.start(activity.getId(), content("No photo"), NOW).submit(NOW))
                .isInstanceOf(ActivityDomainException.class);
    }

    @Test
    void onlyNewContentIsCheckedAndOldContentStaysReadable() {
        ActivityContent half = new ActivityContent(UUID.randomUUID(), UUID.randomUUID(), null, 5, 2, null,
                BigDecimal.TEN, null, null, null, null, TextLanguage.FR, null, null, null, null, null);
        assertThatThrownBy(() -> ActivityRevision.start(activity.getId(), half, NOW))
                .isInstanceOf(ActivityDomainException.class);
        ActivityRevision draft = ActivityRevision.start(activity.getId(), emptyDraft(), NOW);
        assertThatThrownBy(() -> draft.edit(half)).isInstanceOf(ActivityDomainException.class);
    }

    @Test
    void aTranslationIsWholeOrAbsent() {
        ActivityText original = new ActivityText("Titre", "Résumé", "Description", "Le port", "Repas", null, null, null, null);
        ActivityText partial = text("Title");
        assertThatThrownBy(() -> ActivityRevision.start(activity.getId(),
                content(Map.of(TextLanguage.FR, original, TextLanguage.EN, partial), 1000, PHOTO), NOW).submit(NOW))
                .isInstanceOfSatisfying(ActivityDomainException.class,
                        ex -> assertThat(ex.errorCode()).isEqualTo("TRANSLATION_INCOMPLETE"));
        var blank = new ActivityText(" ", "", null, null, null, null, null, null, List.of(" "));
        ActivityContent content = content(Map.of(TextLanguage.FR, original, TextLanguage.AR, blank), 1000, PHOTO);
        assertThat(content.texts()).containsOnlyKeys(TextLanguage.FR);
        ActivityRevision.start(activity.getId(), content, NOW).submit(NOW);
    }

    @Test
    void aTripSaysWherePeopleSleepAndWhatHappensOnEachDay() {
        ActivityRevision.start(activity.getId(), trip("Sahara", PHOTO), NOW).submit(NOW);
        assertThat(trip("Sahara", PHOTO).trip().meals()).as("one entry for each day").hasSize(3).last().isEqualTo(Set.of());

        refused("TRIP_INCOMPLETE", trip(Map.of(TextLanguage.FR, text("Sahara")), 57 * 60, PHOTO));
        ActivityText twoDays = new ActivityText("Sahara", "S", "D", "Douz", null, null, null, "A tent", List.of("Go", "", "Back"));
        refused("TRIP_INCOMPLETE", trip(Map.of(TextLanguage.FR, twoDays), 57 * 60, PHOTO));
        refused("TRANSLATION_INCOMPLETE", trip(Map.of(TextLanguage.FR, tripText("Sahara"), TextLanguage.EN, twoDays), 57 * 60, PHOTO));
    }

    @Test
    void theNightsFitTheDuration() {
        for (int hours : List.of(25, 36, 48, 71)) {
            ActivityRevision.start(activity.getId(), trip(Map.of(TextLanguage.FR, tripText("Sahara")), hours * 60, PHOTO), NOW).submit(NOW);
        }
        refused("NIGHTS_DO_NOT_FIT", trip(Map.of(TextLanguage.FR, tripText("Sahara")), 24 * 60, PHOTO));
        refused("NIGHTS_DO_NOT_FIT", trip(Map.of(TextLanguage.FR, tripText("Sahara")), 72 * 60, PHOTO));
        refused("NIGHTS_MISSING", dayLasting(24 * 60, CancellationPolicy.FLEXIBLE));
        refused("POLICY_ONLY_FOR_TRIPS", dayLasting(120, CancellationPolicy.TRIP));
    }

    @Test
    void aPickupPlaceIsNamedOnce() {
        ActivityContent sample = content("Kayak", PHOTO);
        ActivityContent twice = new ActivityContent(sample.categoryId(), sample.destinationId(), 120, 1, 8, 1000L, null, null,
                CancellationPolicy.FLEXIBLE, sample.languages(), null, TextLanguage.FR, sample.texts(), sample.photos(), null, null,
                List.of(new PickupPlace("Nabeul", 30), new PickupPlace(" nabeul ", 60)));
        assertThatThrownBy(() -> ActivityRevision.start(activity.getId(), twice, NOW)).isInstanceOfSatisfying(ActivityDomainException.class,
                ex -> assertThat(ex.errorCode()).isEqualTo("PICKUP_REPEATED"));
    }

    private static ActivityContent dayLasting(int minutes, CancellationPolicy policy) {
        ActivityContent sample = content("Kayak", PHOTO);
        return new ActivityContent(sample.categoryId(), sample.destinationId(), minutes, 1, 8, 1000L, null, null, policy,
                sample.languages(), null, TextLanguage.FR, sample.texts(), sample.photos(), null, null, null);
    }

    private void refused(String code, ActivityContent content) {
        ActivityRevision draft = ActivityRevision.start(activity.getId(), content, NOW);
        assertThatThrownBy(() -> draft.submit(NOW)).isInstanceOfSatisfying(ActivityDomainException.class,
                ex -> assertThat(ex.errorCode()).isEqualTo(code));
    }

    @Test
    void anArchivedActivityIsFinished() {
        activity.archive(NOW);
        assertThatThrownBy(() -> activity.edited(NOW)).isInstanceOf(ActivityDomainException.class);
        assertThatThrownBy(() -> activity.submitted(NOW)).isInstanceOf(ActivityDomainException.class);
        assertThatThrownBy(() -> activity.reinstate(NOW)).isInstanceOf(ActivityDomainException.class);
    }
}
