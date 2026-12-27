package tn.exploretunisia.review;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.PlatformTransactionManager;
import tn.exploretunisia.commons.audit.AuditRecorder;
import tn.exploretunisia.commons.history.HistoryLog;
import tn.exploretunisia.commons.kafka.FailedEvents;
import tn.exploretunisia.review.review.adapter.in.messaging.BookingEventConsumer;
import tn.exploretunisia.review.review.application.ReviewArchive;
import tn.exploretunisia.testsupport.AuditLogContract;
import tn.exploretunisia.testsupport.HistoryContract;
import tn.exploretunisia.testsupport.FailedEventsContract;
import tn.exploretunisia.testsupport.TestInfrastructure;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;
import java.time.Instant;
import java.util.Collections;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.awaitility.Awaitility.await;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** The rules of reviews over HTTP, with a real database and Kafka. Every test has its own people and activity. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Tag("integration")
class ReviewServiceIT implements AuditLogContract, FailedEventsContract, HistoryContract {

    @DynamicPropertySource
    static void infrastructure(DynamicPropertyRegistry registry) {
        TestInfrastructure.postgres(registry);
        TestInfrastructure.kafka(registry);
    }

    @Autowired
    private HistoryLog historyLog;
    @Autowired
    private MockMvc http;
    @Autowired
    private JsonMapper json;
    @Autowired
    private KafkaTemplate<String, String> kafka;
    @Autowired
    private BookingEventConsumer bookings;
    @Autowired
    private JdbcClient jdbc;
    @Autowired
    private AuditRecorder audit;
    @Autowired
    private PlatformTransactionManager transactions;

    @Autowired
    private ReviewArchive archive;

    private static final String ARCHIVE = "/admin/archive/reviews";

    private final RequestPostProcessor superAdmin = as(UUID.randomUUID(), "SUPER_ADMIN", null);
    private final UUID activity = UUID.randomUUID();
    private final UUID provider = UUID.randomUUID();
    private final UUID travelerId = UUID.randomUUID();
    private final RequestPostProcessor traveler = as(travelerId, "TRAVELER", null);
    private final RequestPostProcessor owner = as(UUID.randomUUID(), "PROVIDER", provider);
    private final RequestPostProcessor moderator = as(UUID.randomUUID(), "MODERATOR", null);

    @AfterEach
    void signOut() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void aCompletedBookingIsReviewedOnceAndOnlyByWhoBooked() throws Exception {
        UUID booking = UUID.randomUUID();
        write(booking, traveler).andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("BOOKING_NOT_FOUND"));

        String completed = completed(booking, Instant.now().minus(Duration.ofDays(1)));
        kafka.send("booking.booking.v1", booking.toString(), completed);
        kafka.send("booking.booking.v1", booking.toString(), completed); // redelivery must be harmless
        await().atMost(Duration.ofSeconds(60)).until(() -> jdbc.sql(
                "SELECT count(*) FROM completed_booking WHERE booking_id = ?").param(booking).query(Long.class).single() == 1);

        // Whether or not a review exists, a stranger learns nothing.
        RequestPostProcessor stranger = as(UUID.randomUUID(), "TRAVELER", null);
        write(booking, stranger).andExpect(status().isNotFound());
        read("/bookings/" + booking + "/review", traveler).andExpect(jsonPath("$.open").value(true))
                .andExpect(jsonPath("$.review").doesNotExist());
        write(booking, traveler).andExpect(status().isCreated()).andExpect(jsonPath("$.status").value("PENDING"));
        write(booking, stranger).andExpect(status().isNotFound());
        read("/bookings/" + booking + "/review", stranger).andExpect(status().isNotFound());
        write(booking, traveler).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("REVIEW_ALREADY_EXISTS"));
    }

    @Test
    void twentyRequestsAtOnceWriteOneReview() throws Exception {
        UUID booking = completedBooking();
        try (var threads = Executors.newFixedThreadPool(20)) {
            List<Integer> answers = threads.invokeAll(Collections.nCopies(20, (Callable<Integer>) () ->
                    write(booking, traveler).andReturn().getResponse().getStatus())).stream().map(done -> {
                        try {
                            return done.get();
                        } catch (Exception ex) {
                            throw new IllegalStateException(ex);
                        }
                    }).toList();
            assertThat(answers).containsOnly(201, 409).containsOnlyOnce(201);
        }
    }

    @Test
    void afterThirtyDaysItIsTooLate() throws Exception {
        UUID late = UUID.randomUUID();
        bookings.onBookingChanged(completed(late, Instant.now().minus(Duration.ofDays(30)).minusSeconds(60)));
        write(late, traveler).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("REVIEW_WINDOW_CLOSED"));
        read("/bookings/" + late + "/review", traveler).andExpect(jsonPath("$.open").value(false));

        UUID justInTime = UUID.randomUUID();
        bookings.onBookingChanged(completed(justInTime, Instant.now().minus(Duration.ofDays(30)).plusSeconds(60)));
        write(justInTime, traveler).andExpect(status().isCreated());
    }

    @Test
    void aProviderCannotReviewTheirOwnActivity() throws Exception {
        write(completedBooking(), as(travelerId, "PROVIDER", provider)).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("REVIEW_OWN_ACTIVITY"));
    }

    @Test
    void aReviewIsPublicOnlyOnceApprovedAndNeverSaysWhoWroteIt() throws Exception {
        String review = written();
        publicReviews().andExpect(jsonPath("$.items").isEmpty());
        read("/admin/reviews/pending?size=100", moderator).andExpect(jsonPath("$.items[?(@.id == '" + review + "')]").exists());

        decide(review, "APPROVED", null).andExpect(status().isOk());
        String body = publicReviews().andExpect(jsonPath("$.items[0].rating").value(4))
                .andExpect(jsonPath("$.items[0].outingMonth").exists()).andReturn().getResponse().getContentAsString();
        assertThat(body).doesNotContain(travelerId.toString(), "bookingId", "userId", "moderat", "status");
        read("/activities/" + activity + "/reviews/summary", null).andExpect(jsonPath("$.averageRating").value(4.0))
                .andExpect(jsonPath("$.totalReviews").value(1));
        read("/providers/" + provider + "/reviews", null).andExpect(jsonPath("$.items[0].activityTitle").value("Kayak"));
        read("/providers/" + provider + "/reviews/summary", null).andExpect(jsonPath("$.totalReviews").value(1));
        assertThat(audited(review)).containsExactly("REVIEW_APPROVED");
    }

    @Test
    void theTravelerNeverSeesTheNotesOfTheStaff() throws Exception {
        UUID booking = completedBooking();
        String review = id(write(booking, traveler));
        decide(review, "REJECTED", "secret note").andExpect(status().isOk());
        for (String path : List.of("/bookings/" + booking + "/review", "/me/reviews")) {
            String body = read(path, traveler).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
            assertThat(body).contains("REJECTED").doesNotContain("secret note", "moderat");
        }
        publicReviews().andExpect(jsonPath("$.items").isEmpty());
    }

    @Test
    void nobodyInTheStaffDecidesAboutTheirOwnReviewOrActivity() throws Exception {
        String review = written();
        for (RequestPostProcessor self : List.of(as(travelerId, "MODERATOR", null), as(UUID.randomUUID(), "MODERATOR", provider))) {
            decide(review, "APPROVED", null, self).andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("REVIEW_OWN_DECISION"));
        }
        assertThat(audited(review)).isEmpty();
    }

    @Test
    void theProviderAnswersOnceAndTheAnswerIsCheckedFirst() throws Exception {
        String review = written();
        reply(review, owner).andExpect(status().isNotFound()); // not public yet, so it does not exist for them
        decide(review, "APPROVED", null);
        reply(review, as(UUID.randomUUID(), "PROVIDER", UUID.randomUUID())).andExpect(status().isNotFound());
        reply(review, traveler).andExpect(status().isForbidden());
        reply(review, owner).andExpect(status().isOk()).andExpect(jsonPath("$.reply.status").value("PENDING"));
        reply(review, owner).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("REVIEW_ALREADY_ANSWERED"));

        publicReviews().andExpect(jsonPath("$.items[0].reply").doesNotExist());
        read("/admin/reviews/replies/pending?size=100", moderator)
                .andExpect(jsonPath("$.items[?(@.id == '" + review + "')].reply.text").value("Thank you"));
        send(post("/api/v1/admin/reviews/" + review + "/reply/moderation"), "{\"status\":\"APPROVED\"}", moderator)
                .andExpect(status().isOk());
        publicReviews().andExpect(jsonPath("$.items[0].reply").value("Thank you"));
        read("/provider/reviews", owner).andExpect(jsonPath("$.items[0].reply.status").value("APPROVED"));
        assertThat(audited(review)).containsExactly("REVIEW_APPROVED", "REVIEW_REPLY_APPROVED");
    }

    @Test
    void aReportedReviewStaysOnlineUntilStaffDecide() throws Exception {
        String review = written();
        report(review, "REVIEW", traveler).andExpect(status().isNotFound()); // nobody learns about what is not public
        decide(review, "APPROVED", null);
        report(review, "REPLY", traveler).andExpect(status().isNotFound());
        report(review, "REVIEW", owner).andExpect(status().isCreated());
        report(review, "REVIEW", owner).andExpect(status().isCreated()); // pressed twice
        assertThat(jdbc.sql("SELECT count(*) FROM review_report WHERE review_id = ?").param(UUID.fromString(review))
                .query(Long.class).single()).isEqualTo(1);
        publicReviews().andExpect(jsonPath("$.items.length()").value(1));
        String queue = read("/admin/reviews/reported?size=100", moderator)
                .andExpect(jsonPath("$.items[?(@.id == '" + review + "')].reports[0].reason").value("Not true"))
                .andReturn().getResponse().getContentAsString();
        assertThat(queue).doesNotContain("reporterId", travelerId.toString());

        settle(review, "REVIEW", "KEEP").andExpect(status().isOk());
        settle(review, "REVIEW", "REMOVE").andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("REVIEW_NOTHING_REPORTED"));
        assertThat(reported()).doesNotContain(review);

        report(review, "REVIEW", owner, "Now with a phone number").andExpect(status().isCreated()); // the same person, again
        assertThat(openReports(review, "REVIEW")).hasSize(1);
        assertThat(reported()).contains(review, "Now with a phone number");
        settle(review, "REVIEW", "REMOVE").andExpect(status().isOk());
        publicReviews().andExpect(jsonPath("$.items").isEmpty());
        assertThat(audited(review)).containsExactly("REVIEW_APPROVED", "REVIEW_REPORTS_KEPT", "REVIEW_REMOVED");
    }

    @Test
    void aStalePageDoesNotOverturnTheDecisionOfAColleague() throws Exception {
        for (List<String> decisions : List.of(List.of("APPROVED", "REJECTED"), List.of("REJECTED", "APPROVED"))) {
            String review = written();
            decide(review, decisions.getFirst(), null).andExpect(status().isOk());
            decide(review, decisions.getLast(), null).andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("REVIEW_STATE_CONFLICT"));
            assertThat(audited(review)).containsExactly("REVIEW_" + decisions.getFirst());

            String answered = written();
            decide(answered, "APPROVED", null);
            reply(answered, owner);
            decideReply(answered, decisions.getFirst()).andExpect(status().isOk());
            decideReply(answered, decisions.getLast()).andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("REVIEW_STATE_CONFLICT"));
            assertThat(audited(answered)).containsExactly("REVIEW_APPROVED", "REVIEW_REPLY_" + decisions.getFirst());
        }
    }

    @Test
    void whatWasRefusedCanBePublishedLater() throws Exception {
        String review = written();
        publishLater(review, "REVIEW", moderator).andExpect(status().isConflict()); // it still waits for its first decision
        decide(review, "REJECTED", "looks like spam").andExpect(status().isOk());
        read("/admin/reviews/refused?size=100", moderator)
                .andExpect(jsonPath("$.items[?(@.id == '" + review + "')].notes").value("looks like spam"));
        for (RequestPostProcessor other : List.of(traveler, owner)) {
            publishLater(review, "REVIEW", other).andExpect(status().isForbidden());
        }
        publishLater(review, "REVIEW", as(travelerId, "MODERATOR", null)).andExpect(jsonPath("$.code").value("REVIEW_OWN_DECISION"));
        publishLater(review, "REPLY", moderator).andExpect(status().isConflict());
        send(post("/api/v1/admin/reviews/" + review + "/publication"), "{\"target\":\"REVIEW\",\"reason\":\" \"}", moderator)
                .andExpect(status().isBadRequest());

        publishLater(review, "REVIEW", moderator).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("APPROVED"));
        publishLater(review, "REVIEW", moderator).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("REVIEW_STATE_CONFLICT"));
        String body = publicReviews().andExpect(jsonPath("$.items[0].comment").value("Lovely"))
                .andReturn().getResponse().getContentAsString();
        assertThat(body).doesNotContain("spam", "Read again");
        read("/activities/" + activity + "/reviews/summary", null).andExpect(jsonPath("$.totalReviews").value(1));

        reply(review, owner);
        decideReply(review, "REJECTED");
        read("/admin/reviews/refused?size=100", moderator).andExpect(jsonPath("$.items[?(@.id == '" + review + "')]").exists());
        publishLater(review, "REPLY", moderator).andExpect(status().isOk());
        publicReviews().andExpect(jsonPath("$.items[0].reply").value("Thank you"));
        assertThat(audited(review)).containsExactly("REVIEW_REJECTED", "REVIEW_PUBLISHED_LATER", "REVIEW_REPLY_REJECTED",
                "REVIEW_REPLY_PUBLISHED_LATER");
        assertThat(jdbc.sql("SELECT event_type FROM outbox_event WHERE aggregate_id = ? ORDER BY sequence").param(review).query(String.class).list())
                .containsExactly("review.submitted.v1", "review.rejected.v1", "review.approved.v1");

        String gone = written();
        decide(gone, "REJECTED", null);
        http.perform(delete("/api/v1/reviews/" + gone).with(traveler)).andExpect(status().isNoContent());
        publishLater(gone, "REVIEW", moderator).andExpect(status().isConflict()); // its author took it back
    }

    @Test
    void aDecisionClosesOnlyTheReportsThatWereShown() throws Exception {
        String review = written();
        decide(review, "APPROVED", null);
        report(review, "REVIEW", owner);
        List<String> shown = openReports(review, "REVIEW");
        report(review, "REVIEW", as(UUID.randomUUID(), "TRAVELER", null), "Arrived later");
        settle(review, "REVIEW", "KEEP", shown).andExpect(status().isOk());
        assertThat(reported()).contains(review, "Arrived later");

        // The same person changes the reason after the page was loaded: what they say now was not read.
        List<String> before = openReports(review, "REVIEW");
        report(review, "REVIEW", owner);
        List<String> own = openReports(review, "REVIEW").stream().filter(id -> !before.contains(id)).toList();
        report(review, "REVIEW", owner, "Another reason");
        settle(review, "REVIEW", "KEEP", own).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("REVIEW_NOTHING_REPORTED"));

        String other = written();
        decide(other, "APPROVED", null);
        settle(other, "REVIEW", "REMOVE", openReports(review, "REVIEW")).andExpect(status().isConflict());
        settle(review, "REPLY", "KEEP", openReports(review, "REVIEW")).andExpect(status().isConflict());
        settle(review, "REVIEW", "KEEP", List.of()).andExpect(status().isBadRequest());
        assertThat(audited(review)).containsExactly("REVIEW_APPROVED", "REVIEW_REPORTS_KEPT");
    }

    @Test
    void aReportedAnswerIsRemovedWithoutTheReview() throws Exception {
        String review = written();
        decide(review, "APPROVED", null);
        reply(review, owner);
        send(post("/api/v1/admin/reviews/" + review + "/reply/moderation"), "{\"status\":\"APPROVED\"}", moderator);
        report(review, "REPLY", traveler).andExpect(status().isCreated());
        settle(review, "REPLY", "REMOVE").andExpect(status().isOk());
        publicReviews().andExpect(jsonPath("$.items.length()").value(1)).andExpect(jsonPath("$.items[0].reply").doesNotExist());
    }

    @Test
    void aReviewTakenBackIsArchivedAndNobodyElseSeesItsWords() throws Exception {
        UUID booking = completedBooking();
        String review = id(write(booking, traveler));
        decide(review, "APPROVED", "note");
        reply(review, owner);
        report(review, "REVIEW", owner);
        List<String> reports = openReports(review, "REVIEW");
        http.perform(delete("/api/v1/reviews/" + review).with(as(UUID.randomUUID(), "TRAVELER", null)))
                .andExpect(status().isNotFound());
        http.perform(delete("/api/v1/reviews/" + review).with(traveler)).andExpect(status().isNoContent());
        http.perform(delete("/api/v1/reviews/" + review).with(traveler)).andExpect(status().isNoContent());
        publicReviews().andExpect(jsonPath("$.items").isEmpty());
        read("/activities/" + activity + "/reviews/summary", null).andExpect(jsonPath("$.totalReviews").value(0));
        read("/me/reviews", traveler).andExpect(jsonPath("$.items").isEmpty());
        read("/bookings/" + booking + "/review", traveler).andExpect(jsonPath("$.open").value(false)).andExpect(jsonPath("$.review").doesNotExist());
        write(booking, traveler).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("REVIEW_ALREADY_EXISTS"));
        decide(review, "APPROVED", null).andExpect(status().isConflict());
        settle(review, "REVIEW", "KEEP", reports).andExpect(status().isConflict()).andExpect(content().string(not(containsString("Lovely"))));
        reply(review, owner).andExpect(status().isNotFound());

        for (RequestPostProcessor other : List.of(moderator, as(UUID.randomUUID(), "ADMIN", null), traveler)) {
            read(ARCHIVE + "?size=100", other).andExpect(status().isForbidden());
            restore(review, other).andExpect(status().isForbidden());
        }
        read(ARCHIVE + "?size=100", superAdmin).andExpect(jsonPath("$.items[?(@.id == '" + review + "')].comment").value("Lovely"))
                .andExpect(jsonPath("$.items[?(@.id == '" + review + "')].endedBy").value("AUTHOR"))
                .andExpect(jsonPath("$.items[?(@.id == '" + review + "')].status").value("APPROVED"));
        restore(review, as(travelerId, "SUPER_ADMIN", null)).andExpect(jsonPath("$.code").value("REVIEW_OWN_DECISION"));
        restore(review, superAdmin).andExpect(status().isNoContent());
        restore(review, superAdmin).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("NOT_ENDED"));
        publicReviews().andExpect(jsonPath("$.items[0].comment").value("Lovely"));
        assertThat(openReports(review, "REVIEW")).isEqualTo(reports);
        assertThat(audited(review)).containsExactly("REVIEW_APPROVED", "REVIEW_RESTORED");
    }

    @Test
    void afterAYearTheWordsAreErasedForGood() throws Exception {
        String review = written(), recent = written();
        decide(review, "APPROVED", "note");
        reply(review, owner);
        for (String one : List.of(review, recent)) {
            http.perform(delete("/api/v1/reviews/" + one).with(traveler)).andExpect(status().isNoContent());
        }
        jdbc.sql("UPDATE review SET valid_to = now() - interval '1 year 1 hour' WHERE id = ?").param(UUID.fromString(review)).update();
        archive.eraseOld();
        assertThat(words(review)).isEmpty();
        assertThat(words(recent)).isNotEmpty();
        read(ARCHIVE + "?size=100", superAdmin).andExpect(jsonPath("$.items[?(@.id == '" + review + "')].erasedAt").isNotEmpty());
        restore(review, superAdmin).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("REVIEW_ERASED"));
        restore(recent, superAdmin).andExpect(status().isNoContent());
    }

    @Test
    void theReviewsOfAClosedAccountLeaveReturnAndAreErasedWithIt() throws Exception {
        UUID booking = completedBooking(), next = completedBooking();
        String review = id(write(booking, traveler)), taken = written();
        decide(review, "APPROVED", null);
        http.perform(delete("/api/v1/reviews/" + taken).with(traveler));
        UUID stranger = UUID.randomUUID();
        report(review, "REVIEW", as(stranger, "TRAVELER", null)).andExpect(status().isCreated());

        account(travelerId, "closed", 3);
        await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> publicReviews().andExpect(jsonPath("$.items").isEmpty()));
        write(next, traveler).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("ACCOUNT_CLOSED"));
        restore(review, superAdmin).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("ACCOUNT_CLOSED"));
        restore(taken, superAdmin).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("ACCOUNT_CLOSED"));

        account(travelerId, "restored", 4);
        await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> publicReviews().andExpect(jsonPath("$.items.length()").value(1)));
        assertThat(jdbc.sql("SELECT ended_by FROM review WHERE id = ?").param(UUID.fromString(taken)).query(String.class).single())
                .as("what the traveler had taken back stays away").isEqualTo("AUTHOR");
        archive.accountClosed(UUID.randomUUID(), travelerId, 3);
        publicReviews().andExpect(jsonPath("$.items.length()").value(1));
        assertThat(jdbc.sql("SELECT event_type FROM outbox_event WHERE aggregate_id = ? ORDER BY sequence").param(review).query(String.class).list())
                .containsExactly("review.submitted.v1", "review.approved.v1", "review.deleted.v1", "review.restored.v1");

        account(travelerId, "erased", 6);
        account(stranger, "erased", 2);
        await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> {
            assertThat(words(review)).isEmpty();
            assertThat(words(taken)).isEmpty();
            assertThat(jdbc.sql("SELECT reason || coalesce(reporter_id::text, '') FROM review_report WHERE review_id = ?")
                    .param(UUID.fromString(review)).query(String.class).single()).isEqualTo("Not true");
        });
        archive.accountRestored(UUID.randomUUID(), travelerId, 7);
        assertThat(words(review)).isEmpty();
    }

    @Test
    void theProviderSeesRatingsByMonthAndWhatWaitsForAnAnswer() throws Exception {
        String june = written(), other = written(), waiting = written();
        for (String one : List.of(june, other)) {
            decide(one, "APPROVED", null);
        }
        reply(june, owner);
        jdbc.sql("UPDATE review SET outing_at = '2027-05-31T23:30:00Z' WHERE id = ?").param(UUID.fromString(june)).update();
        jdbc.sql("UPDATE review SET outing_at = '2027-06-20T08:00:00Z', rating = 5 WHERE id = ?").param(UUID.fromString(other)).update();
        jdbc.sql("UPDATE review SET outing_at = '2027-06-21T08:00:00Z' WHERE id = ?").param(UUID.fromString(waiting)).update();
        read("/provider/reviews/months?from=2027-05&to=2027-06", owner).andExpect(status().isOk()).andExpect(content().json("""
                {"months": [{"month": "2027-06", "reviews": 2, "averageRating": 4.5}]}"""));
        read("/provider/reviews/overview", owner).andExpect(jsonPath("$.unanswered").value(1)).andExpect(jsonPath("$.totalReviews").value(2));
        read("/provider/reviews/overview", as(UUID.randomUUID(), "PROVIDER", UUID.randomUUID())).andExpect(jsonPath("$.totalReviews").value(0));
        read("/provider/reviews/months?from=2027-05&to=2029-06", owner).andExpect(status().isBadRequest());
    }

    @Test
    void theEventsAreInOrderOnOneTopicWithoutTheWords() throws Exception {
        String review = written();
        decide(review, "APPROVED", null);
        http.perform(delete("/api/v1/reviews/" + review).with(traveler));
        List<JsonNode> events = jdbc.sql("SELECT payload FROM outbox_event WHERE aggregate_id = ? AND topic = 'review.review.v1' ORDER BY sequence")
                .param(review).query(String.class).list().stream().map(json::readTree).toList();
        assertThat(events).extracting(event -> event.path("eventType").asString())
                .containsExactly("review.submitted.v1", "review.approved.v1", "review.deleted.v1");
        assertThat(events).extracting(event -> event.path("aggregateVersion").asLong()).isSorted().doesNotHaveDuplicates();
        assertThat(events.get(1).path("payload").path("rating").asInt()).isEqualTo(4);
        assertThat(events.get(1).path("payload").path("providerId").asString()).isEqualTo(provider.toString());
        assertThat(events.toString()).doesNotContain("Lovely", travelerId.toString());
    }

    @Test
    void onlyModeratorsReachTheQueues() throws Exception {
        for (String path : List.of("/admin/reviews/pending", "/admin/reviews/replies/pending", "/admin/reviews/reported",
                "/admin/reviews/refused")) {
            read(path, moderator).andExpect(status().isOk());
            read(path, traveler).andExpect(status().isForbidden());
            read(path, owner).andExpect(status().isForbidden());
            read(path, null).andExpect(status().isUnauthorized());
        }
    }

    private String words(String review) {
        return jdbc.sql("SELECT concat_ws('', comment, rating, reply_text, moderation_notes, reply_notes) FROM review WHERE id = ?")
                .param(UUID.fromString(review)).query(String.class).single();
    }

    private void account(UUID user, String what, int version) {
        kafka.send("identity.account.v1", user.toString(), """
                {"eventId":"%s","eventType":"account.%s.v1","schemaVersion":1,"aggregateVersion":%d,"payload":{"userId":"%s"}}"""
                .formatted(UUID.randomUUID(), what, version, user));
    }

    private ResultActions restore(String review, RequestPostProcessor who) throws Exception {
        return send(post("/api/v1" + ARCHIVE + "/" + review + "/restore"), "{\"reason\": \"Asked by phone\"}", who);
    }

    private static RequestPostProcessor as(UUID user, String role, UUID provider) {
        return jwt().jwt(token -> {
            token.subject(user.toString());
            if (provider != null) {
                token.claim("provider_id", provider.toString());
            }
        }).authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }

    private UUID completedBooking() {
        UUID booking = UUID.randomUUID();
        bookings.onBookingChanged(completed(booking, Instant.now().minus(Duration.ofDays(1))));
        return booking;
    }

    private String written() throws Exception {
        return id(write(completedBooking(), traveler));
    }

    private String completed(UUID booking, Instant end) {
        return """
                {"eventId":"%s","eventType":"booking.completed.v1","schemaVersion":1,"occurredAt":"%s","aggregateId":"%s",
                 "aggregateVersion":3,"payload":{"bookingId":"%s","activityId":"%s","providerId":"%s","customerId":"%s",
                 "status":"COMPLETED","activityTitle":"Kayak","startAt":"%s","endAt":"%s"}}
                """.formatted(UUID.randomUUID(), Instant.now(), booking, booking, activity, provider, travelerId,
                end.minusSeconds(7200), end);
    }

    private ResultActions write(UUID booking, RequestPostProcessor who) throws Exception {
        return send(post("/api/v1/reviews"), "{\"bookingId\":\"%s\",\"rating\":4,\"comment\":\"Lovely\"}".formatted(booking), who);
    }

    private ResultActions decide(String review, String status, String notes) throws Exception {
        return decide(review, status, notes, moderator);
    }

    private ResultActions decide(String review, String status, String notes, RequestPostProcessor who) throws Exception {
        return send(post("/api/v1/admin/reviews/" + review + "/moderation"), "{\"status\":\"%s\",\"moderatorNotes\":%s}"
                .formatted(status, notes == null ? "null" : "\"" + notes + "\""), who);
    }

    private ResultActions publishLater(String review, String target, RequestPostProcessor who) throws Exception {
        return send(post("/api/v1/admin/reviews/" + review + "/publication"),
                "{\"target\":\"%s\",\"reason\":\"Read again\"}".formatted(target), who);
    }

    private ResultActions reply(String review, RequestPostProcessor who) throws Exception {
        return send(post("/api/v1/provider/reviews/" + review + "/reply"), "{\"text\":\"Thank you\"}", who);
    }

    private ResultActions report(String review, String target, RequestPostProcessor who) throws Exception {
        return report(review, target, who, "Not true");
    }

    private ResultActions report(String review, String target, RequestPostProcessor who, String reason) throws Exception {
        return send(post("/api/v1/reviews/" + review + "/reports"),
                "{\"target\":\"%s\",\"reason\":\"%s\"}".formatted(target, reason), who);
    }

    private ResultActions decideReply(String review, String status) throws Exception {
        return send(post("/api/v1/admin/reviews/" + review + "/reply/moderation"), "{\"status\":\"%s\"}".formatted(status), moderator);
    }

    /** As a page that was just loaded; without reports it sends one that is gone. */
    private ResultActions settle(String review, String target, String decision) throws Exception {
        List<String> open = openReports(review, target);
        return settle(review, target, decision, open.isEmpty() ? List.of(UUID.randomUUID().toString()) : open);
    }

    private ResultActions settle(String review, String target, String decision, List<String> reportIds) throws Exception {
        return send(post("/api/v1/admin/reviews/" + review + "/reports/decision"), json.writeValueAsString(
                Map.of("target", target, "decision", decision, "reportIds", reportIds)), moderator);
    }

    private List<String> openReports(String review, String target) throws Exception {
        List<String> ids = new ArrayList<>();
        for (JsonNode item : json.readTree(reported()).path("items")) {
            for (JsonNode report : item.path("reports")) {
                if (item.path("id").asString().equals(review) && report.path("target").asString().equals(target)) {
                    ids.add(report.path("id").asString());
                }
            }
        }
        return ids;
    }

    private ResultActions send(MockHttpServletRequestBuilder request, String body, RequestPostProcessor who) throws Exception {
        return http.perform(request.with(who).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private ResultActions read(String path, RequestPostProcessor who) throws Exception {
        MockHttpServletRequestBuilder request = get("/api/v1" + path);
        return http.perform(who == null ? request : request.with(who));
    }

    private ResultActions publicReviews() throws Exception {
        return read("/activities/" + activity + "/reviews", null).andExpect(status().isOk());
    }

    private String reported() throws Exception {
        return read("/admin/reviews/reported?size=100", moderator).andReturn().getResponse().getContentAsString();
    }

    private String id(ResultActions created) throws Exception {
        return json.readTree(created.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("id").asString();
    }

    private List<String> audited(String review) {
        return jdbc.sql("SELECT action FROM audit_log WHERE target_id = ? ORDER BY occurred_at").param(review)
                .query(String.class).list();
    }

    @Autowired
    private FailedEvents failedEvents;

    @Override
    public FailedEventTools failedEventTools() {
        return new FailedEventTools(failedEvents, jdbc, "booking.booking.v1");
    }

    @Override
    public HistoryTools historyTools() {
        return new HistoryTools(historyLog, jdbc, transactions, Set.of("completed_booking", "account_closure"));
    }

    @Override
    public Tools auditTools() {
        return new Tools(audit, jdbc, transactions);
    }
}
