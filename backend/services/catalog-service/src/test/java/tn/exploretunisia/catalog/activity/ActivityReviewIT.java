package tn.exploretunisia.catalog.activity;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import tn.exploretunisia.catalog.activity.adapter.in.web.dto.ActivityWorkResponse;
import tn.exploretunisia.catalog.activity.adapter.in.web.dto.ActivityWorkSummary;
import tn.exploretunisia.catalog.activity.application.ActivityEditor;
import tn.exploretunisia.catalog.activity.application.ActivityModeration;
import tn.exploretunisia.catalog.activity.application.ActivitySearchFilter;
import tn.exploretunisia.catalog.activity.application.ActivityService;
import tn.exploretunisia.catalog.activity.domain.ActivityAction;
import tn.exploretunisia.catalog.activity.domain.ActivityDomainException;
import tn.exploretunisia.catalog.activity.domain.ActivityStatus;
import tn.exploretunisia.catalog.activity.domain.RevisionStatus;
import tn.exploretunisia.catalog.activity.domain.TextLanguage;
import tn.exploretunisia.commons.error.ResourceNotFoundException;
import tn.exploretunisia.testsupport.TestInfrastructure;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static tn.exploretunisia.catalog.activity.ActivitySamples.content;
import static tn.exploretunisia.catalog.activity.ActivitySamples.emptyDraft;
import static tn.exploretunisia.catalog.activity.ActivitySamples.photo;
import static tn.exploretunisia.catalog.activity.ActivitySamples.signIn;
import static tn.exploretunisia.catalog.activity.ActivitySamples.text;

/** From a draft to the public page, on real PostgreSQL. Travelers only ever see what staff approved. */
@SpringBootTest
@ActiveProfiles("test")
@Tag("integration")
class ActivityReviewIT {

    @DynamicPropertySource
    static void infrastructure(DynamicPropertyRegistry registry) {
        TestInfrastructure.postgres(registry);
        TestInfrastructure.kafka(registry);
    }

    @Autowired
    private ActivityEditor editor;
    @Autowired
    private ActivityModeration moderation;
    @Autowired
    private ActivityService site;
    @Autowired
    private JdbcClient jdbc;

    private final UUID provider = UUID.randomUUID();
    private final UUID providerUser = UUID.randomUUID();
    private final UUID moderator = UUID.randomUUID();

    @BeforeEach
    void start() {
        asProvider();
    }

    @AfterEach
    void signOut() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void travelersSeeTheApprovedVersionUntilTheNextOneIsApproved() {
        ActivityWorkResponse sent = submitted("Kayak au lever du soleil");
        UUID id = sent.id();
        assertHidden(id);
        asModerator();
        assertThat(moderation.list(ActivityStatus.PENDING_REVIEW, 0, 50).items())
                .extracting(ActivityWorkSummary::id).contains(id);
        moderation.approve(id, sent.version());
        assertThat(site.getPublic(id).title()).isEqualTo("Kayak au lever du soleil");

        asProvider();
        UUID photo = site.getPublic(id).photos().getFirst().id();
        var changed = content(Map.of(TextLanguage.FR, text("Kayak de nuit"), TextLanguage.AR, text("كاياك")), 60_000, photo);
        ActivityWorkResponse edited = editor.save(id, editor.get(id).version(), changed);
        assertThat(edited.status()).isEqualTo(ActivityStatus.PUBLISHED);
        assertThat(edited.open().status()).isEqualTo(RevisionStatus.DRAFT);
        assertPublic(id, "Kayak au lever du soleil", 45_000);
        ActivityWorkResponse again = editor.submit(id, edited.version());
        assertPublic(id, "Kayak au lever du soleil", 45_000);
        assertThat(found("kayak de nuit")).as("the search does not reveal it either").doesNotContain(id);

        asModerator();
        assertThat(moderation.list(ActivityStatus.PENDING_REVIEW, 0, 50).items())
                .filteredOn(line -> line.id().equals(id)).singleElement()
                .satisfies(line -> assertThat(line.published()).isTrue());
        ActivityWorkResponse refused = moderation.reject(id, again.version(), "The price is unclear");
        assertPublic(id, "Kayak au lever du soleil", 45_000);

        asProvider();
        assertThat(editor.get(id).open().decisionReason()).isEqualTo("The price is unclear");
        ActivityWorkResponse sentAgain = editor.submit(id, editor.save(id, refused.version(), changed).version());
        asModerator();
        ActivityWorkResponse done = moderation.approve(id, sentAgain.version());
        assertPublic(id, "Kayak de nuit", 60_000);
        assertThat(site.getPublic(id).texts()).containsOnlyKeys(TextLanguage.FR, TextLanguage.AR);
        assertThat(found("كاياك")).contains(id);
        assertThat(done.open()).isNull();
        assertThat(done.history()).extracting(ActivityWorkResponse.Event::action).containsExactly(
                ActivityAction.CREATED, ActivityAction.SUBMITTED, ActivityAction.APPROVED, ActivityAction.SUBMITTED,
                ActivityAction.REJECTED, ActivityAction.SUBMITTED, ActivityAction.APPROVED);
    }

    @Test
    void aDecisionIsRefusedWhenTheVersionChangedSinceItWasRead() {
        ActivityWorkResponse read = submitted("Read by staff");
        UUID id = read.id();
        ActivityWorkResponse back = editor.withdraw(id, read.version());
        UUID photo = back.open().content().photos().getFirst();
        editor.submit(id, editor.save(id, back.version(), content("Changed meanwhile", photo)).version());
        asModerator();
        assertThatThrownBy(() -> moderation.approve(id, read.version()))
                .isInstanceOf(OptimisticLockingFailureException.class);
        assertThatThrownBy(() -> moderation.reject(id, read.version(), "no"))
                .isInstanceOf(OptimisticLockingFailureException.class);
        assertHidden(id);
        assertThat(audited("ACTIVITY_APPROVED", id)).isZero();
    }

    @Test
    void nothingChangesWhileStaffRead() {
        ActivityWorkResponse sent = submitted("Waiting");
        assertThatThrownBy(() -> editor.save(sent.id(), sent.version(), content("Changed")))
                .isInstanceOf(ActivityDomainException.class);
    }

    @Test
    void twoTabsDoNotOverwriteEachOther() {
        ActivityWorkResponse first = editor.create(content("Tab one"));
        editor.save(first.id(), first.version(), content("Tab two"));
        assertThatThrownBy(() -> editor.save(first.id(), first.version(), content("Tab one again")))
                .isInstanceOf(OptimisticLockingFailureException.class);
    }

    @Test
    void anApprovalAndAWithdrawalAtTheSameMomentHaveOneResult() throws Exception {
        for (int round = 0; round < 10; round++) {
            asProvider();
            ActivityWorkResponse sent = submitted("Race " + round);
            Callable<Boolean> approve = () -> {
                asModerator();
                return succeeds(() -> moderation.approve(sent.id(), sent.version()));
            };
            Callable<Boolean> withdraw = () -> {
                asProvider();
                return succeeds(() -> editor.withdraw(sent.id(), sent.version()));
            };
            try (var both = Executors.newFixedThreadPool(2)) {
                List<Future<Boolean>> results = both.invokeAll(List.of(approve, withdraw));
                assertThat(results.get(0).get()).isNotEqualTo(results.get(1).get());
            }
        }
    }

    @Test
    void someoneElsesActivityDoesNotExist() {
        ActivityWorkResponse sent = submitted("Mine");
        UUID id = sent.id();
        UUID photo = sent.open().content().photos().getFirst();
        signIn(UUID.randomUUID(), UUID.randomUUID());
        assertThatThrownBy(() -> editor.get(id)).isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> editor.save(id, sent.version(), content("x")))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> editor.submit(id, sent.version())).isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> editor.withdraw(id, sent.version())).isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> editor.discard(id, sent.version())).isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> editor.archive(id, sent.version())).isInstanceOf(ResourceNotFoundException.class);
        assertThat(editor.list(PageRequest.of(0, 20)).items()).isEmpty();
        UUID own = editor.create(emptyDraft()).id();
        assertThatThrownBy(() -> editor.save(own, editor.get(own).version(), content("Borrowed photo", photo)))
                .isInstanceOf(ActivityDomainException.class);
    }

    @Test
    void staffDoNotDecideAboutTheirOwnActivity() {
        ActivityWorkResponse sent = submitted("My own");
        assertThatThrownBy(() -> moderation.approve(sent.id(), sent.version()))
                .isInstanceOf(ActivityDomainException.class).hasMessageContaining("Another staff member");
        assertHidden(sent.id());
    }

    @Test
    void aSuspensionHidesAnActivityAndAChangeCanBeDiscarded() {
        UUID id = published("Boat");
        ActivityWorkResponse draft = editor.save(id, editor.get(id).version(), content("Never sent"));
        assertThat(editor.discard(id, draft.version()).open()).isNull();
        assertPublic(id, "Boat", 45_000);

        asModerator();
        moderation.suspend(id, "Unsafe boat");
        assertHidden(id);
        asProvider();
        assertThat(editor.get(id).history().getLast().reason()).isEqualTo("Unsafe boat");
        asModerator();
        moderation.reinstate(id);
        assertPublic(id, "Boat", 45_000);
        assertThatThrownBy(() -> moderation.reinstate(id)).isInstanceOf(ActivityDomainException.class);
        asProvider();
        editor.archive(id, editor.get(id).version());
        assertHidden(id);
    }

    @Test
    void anArchivedActivityLeavesTheQueue() {
        ActivityWorkResponse sent = submitted("Gone");
        editor.archive(sent.id(), sent.version());
        asModerator();
        assertThat(moderation.list(ActivityStatus.PENDING_REVIEW, 0, 50).items())
                .extracting(ActivityWorkSummary::id).doesNotContain(sent.id());
        assertThat(events(sent.id())).as("other services never knew it").isEmpty();
    }

    @Test
    void everyPublicChangeIsOneEventInOrderAndADraftIsNone() {
        UUID id = published("Boat");
        UUID photo = site.getPublic(id).photos().getFirst().id();
        ActivityWorkResponse sent = editor.submit(id,
                editor.save(id, editor.get(id).version(), content("Bigger boat", photo)).version());
        asModerator();
        moderation.approve(id, sent.version());
        moderation.suspend(id, "Unsafe");
        moderation.reinstate(id);
        asProvider();
        editor.archive(id, editor.get(id).version());

        assertThat(events(id)).containsExactly(
                "activity.published.v1 PUBLISHED Boat", "activity.updated.v1 PUBLISHED Bigger boat",
                "activity.suspended.v1 SUSPENDED Bigger boat", "activity.reinstated.v1 PUBLISHED Bigger boat",
                "activity.archived.v1 ARCHIVED Bigger boat");
        assertThat(jdbc.sql("SELECT (payload::json->>'aggregateVersion')::bigint FROM outbox_event "
                        + "WHERE topic = 'catalog.activity.v1' AND aggregate_id = ? ORDER BY sequence")
                .param(id.toString()).query(Long.class).list()).isSorted().doesNotHaveDuplicates();
        for (String action : List.of("ACTIVITY_SUSPENDED", "ACTIVITY_REINSTATED")) {
            assertThat(audited(action, id)).as(action).isOne();
        }
        assertThat(audited("ACTIVITY_APPROVED", id)).isEqualTo(2);
    }

    /** The provider gets a message; booking-service must not learn of a version that was refused. */
    @Test
    void aRejectionOnlyNamesTheActivity() {
        ActivityWorkResponse sent = submitted("Boat");
        asModerator();
        moderation.reject(sent.id(), sent.version(), "Say where you leave from");
        String payload = jdbc.sql("SELECT payload FROM outbox_event WHERE aggregate_id = ? AND event_type = 'activity.rejected.v1'")
                .param(sent.id().toString()).query(String.class).single();
        assertThat(payload).contains("Boat").doesNotContain("Say where", "priceAmount", "status");
    }

    private ActivityWorkResponse submitted(String title) {
        ActivityWorkResponse draft = editor.create(emptyDraft());
        UUID photo = photo(jdbc, draft.id());
        return editor.submit(draft.id(), editor.save(draft.id(), draft.version(), content(title, photo)).version());
    }

    private UUID published(String title) {
        ActivityWorkResponse sent = submitted(title);
        asModerator();
        moderation.approve(sent.id(), sent.version());
        asProvider();
        return sent.id();
    }

    private void asProvider() {
        signIn(providerUser, provider);
    }

    private void asModerator() {
        signIn(moderator, null);
    }

    private void assertPublic(UUID id, String title, long price) {
        assertThat(site.getPublic(id).title()).isEqualTo(title);
        assertThat(site.getPublic(id).priceAmount()).isEqualTo(price);
        assertThat(found(null)).contains(id);
    }

    private void assertHidden(UUID id) {
        assertThatThrownBy(() -> site.getPublic(id)).isInstanceOf(ResourceNotFoundException.class);
        assertThat(found(null)).doesNotContain(id);
    }

    private List<UUID> found(String words) {
        return site.searchPublic(ActivitySearchFilter.ofText(words), 0, 100).items().stream().map(item -> item.id()).toList();
    }

    private long audited(String action, UUID id) {
        return jdbc.sql("SELECT count(*) FROM audit_log WHERE action = ? AND target_id = ? AND actor_id = ?")
                .params(action, id.toString(), moderator).query(Long.class).single();
    }

    private List<String> events(UUID id) {
        return jdbc.sql("SELECT event_type || ' ' || (payload::json->'payload'->>'status') || ' ' "
                        + "|| (payload::json->'payload'->>'title') FROM outbox_event WHERE aggregate_id = ? ORDER BY sequence")
                .param(id.toString()).query(String.class).list();
    }

    private static boolean succeeds(Runnable action) {
        try {
            action.run();
            return true;
        } catch (RuntimeException ex) {
            return false;
        }
    }
}
