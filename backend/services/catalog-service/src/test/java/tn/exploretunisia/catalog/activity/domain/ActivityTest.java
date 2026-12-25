package tn.exploretunisia.catalog.activity.domain;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ActivityTest {

    private static final Instant NOW = Instant.parse("2026-01-01T10:00:00Z");
    private final UUID providerId = UUID.randomUUID();
    private final UUID categoryId = UUID.randomUUID();
    private final UUID destinationId = UUID.randomUUID();

    private Activity draft() {
        return Activity.createDraft(providerId, "boat-trip-el-haouaria", categoryId, destinationId, NOW);
    }

    private void fillRequiredDetails(Activity activity) {
        activity.updateDetails("Boat trip", "Summary", "Description", 120, 1, 10,
                new BigDecimal("45.00"), "TND", "Port", new BigDecimal("37.048900"),
                new BigDecimal("11.017200"), "FLEXIBLE", "Guide", "Food", "None",
                Set.of(LanguageCode.FR, LanguageCode.EN), Set.of("sea", "family"), NOW);
    }

    @Test
    void newActivityStartsAsDraft() {
        assertThat(draft().getStatus()).isEqualTo(ActivityStatus.DRAFT);
    }

    @Test
    void cannotPublishBeforeReview() {
        Activity activity = draft();
        fillRequiredDetails(activity);
        assertThatThrownBy(() -> activity.publish(NOW))
                .isInstanceOf(ActivityDomainException.class)
                .hasMessageContaining("DRAFT");
    }

    @Test
    void happyPathDraftToPublished() {
        Activity activity = draft();
        fillRequiredDetails(activity);
        activity.submitForReview(NOW);
        assertThat(activity.getStatus()).isEqualTo(ActivityStatus.PENDING_REVIEW);
        activity.publish(NOW);
        assertThat(activity.getStatus()).isEqualTo(ActivityStatus.PUBLISHED);
        assertThat(activity.getPublishedAt()).isEqualTo(NOW);
    }

    @Test
    void cannotPublishWithoutRequiredFields() {
        Activity activity = draft();
        activity.submitForReview(NOW);
        // No details were ever provided, so required publication fields are missing.
        assertThatThrownBy(() -> activity.publish(NOW)).isInstanceOf(ActivityDomainException.class);
    }

    @Test
    void rejectsInconsistentParticipantRange() {
        Activity activity = draft();
        assertThatThrownBy(() -> activity.updateDetails("Title", null, null, 60, 5, 2,
                new BigDecimal("10.00"), "TND", null, null, null, null, null, null, null,
                Set.of(LanguageCode.EN), Set.of(), NOW))
                .isInstanceOf(ActivityDomainException.class)
                .hasMessageContaining("maxParticipants");
    }

    @Test
    void rejectsNonPositivePrice() {
        Activity activity = draft();
        assertThatThrownBy(() -> activity.updateDetails("Title", null, null, 60, 1, 2,
                new BigDecimal("-1.00"), "TND", null, null, null, null, null, null, null,
                Set.of(LanguageCode.EN), Set.of(), NOW))
                .isInstanceOf(ActivityDomainException.class)
                .hasMessageContaining("price");
    }

    @Test
    void rejectsInvalidCurrency() {
        Activity activity = draft();
        assertThatThrownBy(() -> activity.updateDetails("Title", null, null, 60, 1, 2,
                new BigDecimal("10.00"), "tnd", null, null, null, null, null, null, null,
                Set.of(LanguageCode.EN), Set.of(), NOW))
                .isInstanceOf(ActivityDomainException.class)
                .hasMessageContaining("currency");
    }

    @Test
    void archivedActivityCannotTransition() {
        Activity activity = draft();
        activity.archive(NOW);
        assertThat(activity.getStatus()).isEqualTo(ActivityStatus.ARCHIVED);
        assertThatThrownBy(() -> activity.submitForReview(NOW)).isInstanceOf(ActivityDomainException.class);
    }
}
