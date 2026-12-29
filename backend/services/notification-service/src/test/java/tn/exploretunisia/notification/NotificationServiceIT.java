package tn.exploretunisia.notification;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import tn.exploretunisia.commons.audit.AuditRecorder;
import tn.exploretunisia.commons.kafka.FailedEvents;
import tn.exploretunisia.notification.application.BookingReminders;
import tn.exploretunisia.notification.application.DiskWatch;
import tn.exploretunisia.notification.application.Email;
import tn.exploretunisia.notification.application.EmailDelivery;
import tn.exploretunisia.notification.application.EmailSendException;
import tn.exploretunisia.notification.application.EmailSender;
import tn.exploretunisia.notification.application.NotificationService;
import tn.exploretunisia.notification.application.RecipientContacts;
import tn.exploretunisia.notification.application.StaffAlerts;
import tn.exploretunisia.notification.application.StaffDigest;
import tn.exploretunisia.notification.application.StaffDirectory;
import tn.exploretunisia.notification.application.RecipientContacts.Contact;
import tn.exploretunisia.notification.domain.Audience;
import tn.exploretunisia.notification.domain.Notification;
import tn.exploretunisia.notification.domain.NotificationType;
import tn.exploretunisia.notification.domain.StaffProblem;
import tn.exploretunisia.testsupport.AuditLogContract;
import tn.exploretunisia.testsupport.FailedEventsContract;
import tn.exploretunisia.testsupport.TestInfrastructure;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Events from a real Kafka, messages in a real database, and a mail server that can be switched off. */
@SpringBootTest(properties = {"etx.email.enabled=true", "etx.notification.delivery-interval-ms=3600000",
        "etx.notification.reminder-interval-ms=3600000",
        "etx.notification.staff-interval-ms=3600000", "etx.notification.digest-interval-ms=3600000", "etx.notification.digest-after=00:00", "etx.disk.interval-ms=3600000", "etx.disk.warn-below-percent=101"})
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Tag("integration")
@ExtendWith(OutputCaptureExtension.class)
class NotificationServiceIT implements AuditLogContract, FailedEventsContract {

    private record Sent(String to, Email email) {
    }

    @DynamicPropertySource
    static void infrastructure(DynamicPropertyRegistry registry) {
        TestInfrastructure.postgres(registry);
        TestInfrastructure.kafka(registry);
    }

    @Autowired
    private KafkaTemplate<String, String> kafka;
    @Autowired
    private NotificationService notifications;
    @Autowired
    private EmailDelivery delivery;
    @Autowired
    private BookingReminders reminders;
    @Autowired
    private JdbcClient jdbc;
    @Autowired
    private MockMvc mvc;
    @Autowired
    private AuditRecorder audit;
    @Autowired
    private FailedEvents failedEvents;
    @Autowired
    private PlatformTransactionManager transactions;
    @MockitoBean
    private EmailSender mailServer;
    @MockitoBean
    private RecipientContacts contacts;
    @MockitoBean
    private StaffDirectory staff;
    @Autowired
    private StaffAlerts alerts;
    @Autowired
    private StaffDigest digest;
    @Autowired
    private DiskWatch disk;

    private final List<Sent> sent = new CopyOnWriteArrayList<>();
    private volatile boolean mailServerIsDown;

    private final UUID traveler = UUID.randomUUID();
    private final UUID provider = UUID.randomUUID();
    private final UUID providerUser = UUID.randomUUID();
    private final UUID booking = UUID.randomUUID();
    private final UUID administrator = UUID.randomUUID();
    private Instant start = Instant.now().plus(Duration.ofDays(5));

    @BeforeEach
    void people() {
        jdbc.sql("UPDATE notification SET status = 'SKIPPED' WHERE status IN ('PENDING', 'RETRYING')").update();
        for (String table : List.of("staff_alert", "waiting_work", "staff_digest")) {
            jdbc.sql("DELETE FROM " + table).update();
        }
        when(staff.membersOf("ADMIN")).thenReturn(Set.of(administrator));
        when(contacts.find(any(), anyBoolean())).thenAnswer(call -> Optional.of(new Contact(call.getArgument(0) + "@example.test", null)));
        doAnswer(call -> {
            assertThat(TransactionSynchronizationManager.isActualTransactionActive()).as("no transaction while sending").isFalse();
            if (mailServerIsDown) {
                throw new EmailSendException("down");
            }
            sent.add(new Sent(call.getArgument(0), call.getArgument(1)));
            return null;
        }).when(mailServer).send(any(), any());
        identity("provider.updated.v1", 1);
        await().atMost(Duration.ofSeconds(60)).until(() -> jdbc.sql("SELECT count(*) FROM provider_copy WHERE provider_id = ?")
                .param(provider).query(Long.class).single() == 1);
    }

    @Test
    void aConfirmedBookingIsToldOnceToBothInTheirLanguage(CapturedOutput output) {
        String confirmed = booking("booking.confirmed.v1", 2, "CONFIRMED", "");
        kafka.send("booking.booking.v1", booking.toString(), confirmed);
        kafka.send("booking.booking.v1", booking.toString(), confirmed); // Kafka may deliver an event twice
        awaitMessages(traveler, Audience.TRAVELER, NotificationType.BOOKING_CONFIRMED);
        awaitMessages(providerUser, Audience.PROVIDER, NotificationType.PROVIDER_BOOKING_CONFIRMED);

        delivery.sendWaiting();
        delivery.sendWaiting();

        assertThat(sent).extracting(Sent::to).containsExactlyInAnyOrder(traveler + "@example.test", providerUser + "@example.test");
        assertThat(sentTo(traveler).html()).contains("dir=\"rtl\"", "Kayak", "91");
        assertThat(sentTo(providerUser).text()).contains("Une réservation est payée").doesNotContain("TND");
        assertThat(output.getAll()).doesNotContain("@example.test");
    }

    @Test
    void aMailServerThatIsDownDelaysTheEmailsAndLosesNone() {
        mailServerIsDown = true;
        send(booking("booking.confirmed.v1", 2, "CONFIRMED", ""));
        awaitMessages(traveler, Audience.TRAVELER, NotificationType.BOOKING_CONFIRMED);
        delivery.sendWaiting();
        assertThat(sent).isEmpty();
        assertThat(emailStatus(traveler)).containsExactly("RETRYING");

        mailServerIsDown = false;
        delivery.sendWaiting(); // the first one waits a minute, the other was not tried
        jdbc.sql("UPDATE notification SET next_retry_at = now() - interval '1 minute' WHERE status = 'RETRYING'").update();
        delivery.sendWaiting();
        assertThat(sent).hasSize(2);
        assertThat(emailStatus(traveler)).containsExactly("SENT");
    }

    @Test
    void twoProgramsNeverSendTheSameEmail() throws Exception {
        send(booking("booking.confirmed.v1", 2, "CONFIRMED", ""));
        awaitMessages(traveler, Audience.TRAVELER, NotificationType.BOOKING_CONFIRMED);
        try (var threads = Executors.newFixedThreadPool(4)) {
            for (var run : threads.invokeAll(java.util.Collections.nCopies(4, (Callable<Void>) () -> {
                delivery.sendWaiting();
                return null;
            }))) {
                run.get();
            }
        }
        assertThat(sent).hasSize(2);
    }

    @Test
    void anAccountWithoutAnAddressIsAFailureAndNeverSent() {
        when(contacts.find(any(), anyBoolean())).thenReturn(Optional.empty());
        send(booking("booking.confirmed.v1", 2, "CONFIRMED", ""));
        awaitMessages(traveler, Audience.TRAVELER, NotificationType.BOOKING_CONFIRMED);
        delivery.sendWaiting();
        assertThat(sent).isEmpty();
        assertThat(emailStatus(traveler)).containsExactly("FAILED");
    }

    @Test
    void theReminderComesOnceTheDayBefore() {
        send(booking("booking.confirmed.v1", 2, "CONFIRMED", ""));
        awaitMessages(traveler, Audience.TRAVELER, NotificationType.BOOKING_CONFIRMED);
        reminders.remind();
        assertThat(types(traveler, Audience.TRAVELER)).doesNotContain(NotificationType.BOOKING_REMINDER);

        aDayBeforeTheStart();
        reminders.remind();
        reminders.remind();
        assertThat(types(traveler, Audience.TRAVELER)).filteredOn(NotificationType.BOOKING_REMINDER::equals).hasSize(1);
    }

    @Test
    void aCancelledBookingIsNeverRemindedEvenWhenTheEmailWasWaiting() {
        send(booking("booking.confirmed.v1", 2, "CONFIRMED", ""));
        awaitMessages(traveler, Audience.TRAVELER, NotificationType.BOOKING_CONFIRMED);
        delivery.sendWaiting();
        aDayBeforeTheStart();
        reminders.remind();
        send(booking("booking.cancelled.v1", 3, "CANCELLED", ",\"cancelledBy\":\"PROVIDER\",\"refundAmount\":91000"));
        awaitMessages(traveler, Audience.TRAVELER, NotificationType.BOOKING_CONFIRMED, NotificationType.BOOKING_REMINDER,
                NotificationType.BOOKING_CANCELLED);
        sent.clear();
        delivery.sendWaiting();
        assertThat(sent).singleElement().satisfies(one -> assertThat(one.email().html()).contains("ألغى مقدم النشاط"));
        // The provider did it, so nobody tells them.
        assertThat(types(providerUser, Audience.PROVIDER)).containsExactly(NotificationType.PROVIDER_BOOKING_CONFIRMED);
    }

    @Test
    void aConfirmationThatWaitedIsNotSentAfterTheCancellation() {
        mailServerIsDown = true;
        send(booking("booking.confirmed.v1", 2, "CONFIRMED", ""));
        awaitMessages(traveler, Audience.TRAVELER, NotificationType.BOOKING_CONFIRMED);
        delivery.sendWaiting();
        send(booking("booking.cancelled.v1", 3, "CANCELLED", ",\"cancelledBy\":\"TRAVELER\",\"refundAmount\":91000"));
        awaitMessages(traveler, Audience.TRAVELER, NotificationType.BOOKING_CONFIRMED, NotificationType.BOOKING_CANCELLED);

        mailServerIsDown = false;
        jdbc.sql("UPDATE notification SET next_retry_at = now() - interval '1 minute' WHERE status = 'RETRYING'").update();
        delivery.sendWaiting();
        assertThat(sent).extracting(one -> one.email().subject()).hasSize(2)
                .noneMatch(subject -> subject.contains("مؤكد") || subject.contains("Nouvelle"));
        assertThat(emailStatus(traveler)).containsExactlyInAnyOrder("SKIPPED", "SENT");
    }

    @Test
    void whoBooksInTheLastHoursIsNotReminded() {
        start = Instant.now().plus(Duration.ofHours(13));
        send(booking("booking.confirmed.v1", 2, "CONFIRMED", ""));
        awaitMessages(traveler, Audience.TRAVELER, NotificationType.BOOKING_CONFIRMED);
        reminders.remind();
        assertThat(types(traveler, Audience.TRAVELER)).doesNotContain(NotificationType.BOOKING_REMINDER);
    }

    @Test
    void anUnpaidBookingSaysNothingToTheProviderAndAnOldEventNothingToAnybody() {
        send(booking("booking.created.v1", 1, "PENDING_PAYMENT", ""));
        send(booking("booking.cancelled.v1", 3, "CANCELLED", ",\"cancelledBy\":\"TRAVELER\""));
        send(booking("booking.confirmed.v1", 2, "CONFIRMED", "")); // replayed after a newer one
        send(event("booking.confirmed.v1", 9, Instant.now().minus(Duration.ofDays(3)), bookingPayload("CONFIRMED", "")));
        payment("payment.failed.v1"); // on another topic, so it says nothing about the order
        send(booking("booking.completed.v1", 10, "COMPLETED", ""));
        await().atMost(Duration.ofSeconds(30)).until(() -> jdbc.sql("SELECT count(*) FROM booking_copy WHERE booking_id = ? AND version = 10")
                .param(booking).query(Long.class).single() == 1);
        awaitMessages(traveler, Audience.TRAVELER, NotificationType.BOOKING_CANCELLED, NotificationType.PAYMENT_FAILED,
                NotificationType.REVIEW_REMINDER);
        assertThat(types(providerUser, Audience.PROVIDER)).isEmpty();
    }

    @Test
    void afterTheOutingTheTravelerIsInvitedOnce() {
        String completed = booking("booking.completed.v1", 4, "COMPLETED", "");
        send(completed);
        send(completed);
        awaitMessages(traveler, Audience.TRAVELER, NotificationType.REVIEW_REMINDER);
        delivery.sendWaiting();
        delivery.sendWaiting();
        assertThat(sent).singleElement().satisfies(one -> {
            assertThat(one.to()).startsWith(traveler.toString());
            assertThat(one.email().text()).contains("/ar/bookings/" + booking + "/review");
        });
        assertThat(types(providerUser, Audience.PROVIDER)).isEmpty();
    }

    @Test
    void aProviderHearsOfAPublishedReviewOnTheSiteOnly() {
        String review = "{\"reviewId\":\"%s\",\"activityId\":\"%s\",\"providerId\":\"%s\",\"activityTitle\":\"Kayak\"}"
                .formatted(UUID.randomUUID(), UUID.randomUUID(), provider);
        for (String type : List.of("review.submitted.v1", "review.approved.v1", "review.rejected.v1", "review.deleted.v1")) {
            kafka.send("review.review.v1", "r", event(type, 1, Instant.now(), review));
        }
        awaitMessages(providerUser, Audience.PROVIDER, NotificationType.PROVIDER_REVIEW_PUBLISHED);
        delivery.sendWaiting();
        assertThat(sent).isEmpty();
    }

    @Test
    void aRefundIsSentByEmailAndAFailedPaymentOnlyShown() {
        payment("payment.failed.v1");
        payment("payment.succeeded.v1");
        payment("refund.completed.v1");
        awaitMessages(traveler, Audience.TRAVELER, NotificationType.PAYMENT_FAILED, NotificationType.PAYMENT_SUCCEEDED,
                NotificationType.REFUND_COMPLETED);
        delivery.sendWaiting();
        assertThat(sent).singleElement().satisfies(one -> assertThat(one.email().text()).contains("45,500 TND"));
    }

    @Test
    void aClosedAccountGetsOneLastEmailAndNothingElseUntilItIsRestored() {
        mailServerIsDown = true;
        send(booking("booking.completed.v1", 4, "COMPLETED", ""));
        awaitMessages(traveler, Audience.TRAVELER, NotificationType.REVIEW_REMINDER);
        delivery.sendWaiting();
        mailServerIsDown = false;
        account("closed", 2, ",\"language\":\"fr\",\"restorableUntil\":\"2027-12-27T10:00:00Z\"");
        awaitEmails("SKIPPED", "PENDING");
        payment("refund.completed.v1");
        jdbc.sql("UPDATE notification SET next_retry_at = now() - interval '1 minute' WHERE status = 'RETRYING'").update();
        delivery.sendWaiting();
        assertThat(sent).singleElement().satisfies(one -> assertThat(one.email().text()).contains("Votre compte est fermé", "2027"));
        verify(contacts).find(traveler, true);

        account("restored", 3, "");
        await().atMost(Duration.ofSeconds(30)).until(() -> !jdbc.sql("SELECT closed FROM account_closure WHERE user_id = ?").param(traveler)
                .query(Boolean.class).single());
        assertThat(types(traveler, Audience.TRAVELER)).as("not told while it was closed").containsExactly(NotificationType.REVIEW_REMINDER);
        payment("refund.completed.v1");
        awaitMessages(traveler, Audience.TRAVELER, NotificationType.REVIEW_REMINDER, NotificationType.REFUND_COMPLETED);

        account("erased", 6, "");
        await().atMost(Duration.ofSeconds(30)).until(() -> jdbc.sql("SELECT count(*) FROM notification WHERE recipient_id = ?").param(traveler)
                .query(Long.class).single() == 0);
    }

    private void account(String what, int version, String more) {
        kafka.send("identity.account.v1", traveler.toString(), event("account." + what + ".v1", version, Instant.now(),
                "{\"userId\":\"" + traveler + "\"" + more + "}"));
    }

    private void awaitEmails(String... statuses) {
        await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> assertThat(emailStatus(traveler)).containsExactlyInAnyOrder(statuses));
    }

    @Test
    void aProviderHearsTheDecisionsOfStaff() {
        identity("provider.approved.v1", 2);
        String activity = "{\"activityId\":\"%s\",\"providerId\":\"%s\",\"title\":\"Kayak\"}".formatted(UUID.randomUUID(), provider);
        for (String type : List.of("activity.rejected.v1", "activity.published.v1", "activity.archived.v1")) {
            kafka.send("catalog.activity.v1", "a", event(type, 1, Instant.now(), activity));
        }
        awaitMessages(providerUser, Audience.PROVIDER, NotificationType.PROVIDER_APPROVED, NotificationType.ACTIVITY_REJECTED,
                NotificationType.ACTIVITY_APPROVED);
        assertThat(types(providerUser, Audience.TRAVELER)).isEmpty();
    }

    @Test
    void aHotelHearsWhatTheTeamDecidedAboutIt() {
        UUID hotel = UUID.randomUUID();
        UUID partner = UUID.randomUUID();
        int version = 1;
        for (String type : List.of("refused", "accepted", "updated", "suspended", "reactivated", "closed", "erased")) {
            kafka.send("identity.partner.v1", partner.toString(), event("partner." + type + ".v1", version++, Instant.now(),
                    "{\"partnerId\":\"%s\",\"userId\":\"%s\",\"name\":\"Dar\",\"code\":null,\"status\":\"ACTIVE\"}".formatted(partner, hotel)));
        }
        kafka.send("payment.partner.v1", partner.toString(), event("partner.payout-account-changed.v1", 1, Instant.now(),
                "{\"partnerId\":\"%s\",\"userId\":\"%s\"}".formatted(partner, hotel)));
        awaitMessages(hotel, Audience.PROVIDER, NotificationType.PARTNER_REFUSED, NotificationType.PARTNER_ACCEPTED,
                NotificationType.PARTNER_SUSPENDED, NotificationType.PARTNER_REACTIVATED, NotificationType.PARTNER_BANK_DETAILS_CHANGED);
        assertThat(types(hotel, Audience.TRAVELER)).isEmpty();
    }

    @Test
    void everyoneReadsOnlyTheirOwn() throws Exception {
        send(booking("booking.confirmed.v1", 2, "CONFIRMED", ""));
        awaitMessages(traveler, Audience.TRAVELER, NotificationType.BOOKING_CONFIRMED);
        UUID id = notifications.getUserNotifications(traveler, Audience.TRAVELER, PageRequest.of(0, 1)).getContent().getFirst().getId();
        RequestPostProcessor stranger = as(UUID.randomUUID());

        mvc.perform(get("/api/v1/notifications/" + id).with(stranger)).andExpect(status().isNotFound());
        mvc.perform(post("/api/v1/notifications/" + id + "/read").with(stranger)).andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/notifications/unread-count").with(as(traveler))).andExpect(jsonPath("$.unread").value(1));
        mvc.perform(get("/api/v1/notifications").with(as(traveler))).andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].details.activityTitle").value("Kayak"))
                .andExpect(jsonPath("$.items[0].details.amount").value(91000));
        mvc.perform(post("/api/v1/notifications/" + id + "/read").with(as(traveler))).andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/notifications/unread-count").with(as(traveler))).andExpect(jsonPath("$.unread").value(0));
        mvc.perform(get("/api/v1/notifications/unread-count")).andExpect(status().isUnauthorized());
        // The email is another row: nobody reads its delivery through this API.
        UUID email = jdbc.sql("SELECT id FROM notification WHERE recipient_id = ? AND channel = 'EMAIL'").param(traveler)
                .query(UUID.class).single();
        mvc.perform(get("/api/v1/notifications/" + email).with(as(traveler))).andExpect(status().isNotFound());
    }

    @Test
    void anAdministratorSendsAFailedEmailAgain() throws Exception {
        when(contacts.find(any(), anyBoolean())).thenReturn(Optional.empty());
        send(booking("booking.confirmed.v1", 2, "CONFIRMED", ""));
        awaitMessages(traveler, Audience.TRAVELER, NotificationType.BOOKING_CONFIRMED);
        delivery.sendWaiting();
        String failed = jdbc.sql("SELECT id FROM notification WHERE recipient_id = ? AND channel = 'EMAIL'").param(traveler)
                .query(UUID.class).single().toString();
        String path = "/api/v1/admin/failed-emails";
        RequestPostProcessor admin = jwt().jwt(token -> token.subject(UUID.randomUUID().toString()))
                .authorities(new SimpleGrantedAuthority("ROLE_ADMIN"));

        mvc.perform(get(path)).andExpect(status().isUnauthorized());
        mvc.perform(get(path).with(as(traveler))).andExpect(status().isForbidden());
        mvc.perform(post(path + "/" + failed + "/send-again").with(as(traveler))).andExpect(status().isForbidden());
        String list = mvc.perform(get(path + "?size=100").with(admin)).andExpect(status().isOk())
                .andExpect(jsonPath("$.items[?(@.id == '" + failed + "')].reason").value("The account has no verified address"))
                .andReturn().getResponse().getContentAsString();
        assertThat(list).doesNotContain("@example.test", "Kayak");

        when(contacts.find(any(), anyBoolean())).thenAnswer(call -> Optional.of(new Contact(call.getArgument(0) + "@example.test", null)));
        mvc.perform(post(path + "/" + failed + "/send-again").with(admin)).andExpect(status().isNoContent());
        mvc.perform(post(path + "/" + failed + "/send-again").with(admin)).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("EMAIL_NOT_FAILED"));
        delivery.sendWaiting();
        assertThat(sent).extracting(Sent::to).containsExactly(traveler + "@example.test");
        assertThat(jdbc.sql("SELECT action FROM audit_log WHERE target_id = ?").param(failed).query(String.class).list())
                .containsExactly("EMAIL_SENT_AGAIN");
        String shown = jdbc.sql("SELECT id FROM notification WHERE recipient_id = ? AND channel = 'IN_APP'").param(traveler)
                .query(UUID.class).single().toString();
        mvc.perform(post(path + "/" + shown + "/send-again").with(admin)).andExpect(status().isNotFound());
    }

    @Test
    void theTeamIsToldAtOnceThenOnceAnHour() {
        UUID accountant = UUID.randomUUID();
        when(staff.membersOf("FINANCE")).thenReturn(Set.of(accountant));
        payment("refund.failed.v1");
        awaitProblem("REFUND_TO_HANDLE", 1);
        alerts.tell();
        payment("refund.failed.v1");
        payment("refund.failed.v1");
        awaitProblem("REFUND_TO_HANDLE", 2);
        alerts.tell();
        delivery.sendWaiting();
        assertThat(sent).as("the second email waits for an hour").extracting(Sent::to).containsExactly(accountant + "@example.test");
        assertThat(sentTo(accountant).text()).contains(" : 1", "/finance/refunds").doesNotContain(traveler.toString(), "TND");

        jdbc.sql("UPDATE staff_alert SET told_at = told_at - interval '1 hour'").update();
        alerts.tell();
        alerts.tell();
        delivery.sendWaiting();
        assertThat(sent).hasSize(2).last().satisfies(second -> assertThat(second.email().text()).contains(" : 2"));
        assertThat(types(traveler, Audience.TRAVELER)).isEmpty();
    }

    @Test
    void withoutAnyoneInFinanceTheAdministratorsAreTold() {
        payment("payment.reconciliation.required.v1");
        awaitProblem("PAYMENT_TO_CHECK", 1);
        when(staff.membersOf("FINANCE")).thenThrow(new EmailSendException("identity-service is down"));
        alerts.tell();
        doReturn(Set.of()).when(staff).membersOf("FINANCE");
        alerts.tell();
        assertThat(emailStatus(administrator)).as("nothing was lost while identity-service was down").hasSize(1);
    }

    @Test
    void aFailedEventIsToldWhereverItHappened() {
        kafka.send("operations.failure.v1", "f", event("event.given-up.v1", 1, Instant.now(), """
                {"service":"booking-service","topic":"payment.payment.v1"}"""));
        awaitProblem("EVENT_GIVEN_UP", 1);
        kafka.send("booking.booking.v1", "k", "not json"); // this service fails itself
        awaitProblem("EVENT_GIVEN_UP", 2);
        alerts.tell();
        assertThat(emailStatus(administrator)).hasSize(1);
        jdbc.sql("UPDATE failed_event SET status = 'GIVEN_UP', closed_at = now() WHERE status = 'OPEN'").update();
    }

    @Test
    void aFailedEmailIsToldButNeverOneToTheTeam() {
        when(contacts.find(any(), anyBoolean())).thenReturn(Optional.empty());
        send(booking("booking.confirmed.v1", 2, "CONFIRMED", ""));
        awaitMessages(traveler, Audience.TRAVELER, NotificationType.BOOKING_CONFIRMED);
        delivery.sendWaiting();
        alerts.tell();
        delivery.sendWaiting();
        assertThat(emailStatus(administrator)).containsExactly("FAILED");
        assertThat(waiting("EMAIL_GIVEN_UP")).isZero();
    }

    @Test
    void aDiskThatFillsUpIsToldOnceADay() {
        disk.look();
        alerts.tell();
        disk.look();
        alerts.tell();
        assertThat(emailStatus(administrator)).hasSize(1);

        assertThat(waiting("DISK_NEARLY_FULL")).isEqualTo(1);
        alerts.solved(StaffProblem.DISK_NEARLY_FULL);
        assertThat(waiting("DISK_NEARLY_FULL")).as("no email tomorrow about a disk that was enlarged today").isZero();
    }

    @Test
    void onceADayEachPartOfTheTeamReadsWhatWaitsForIt() {
        UUID moderator = UUID.randomUUID();
        when(staff.membersOf("MODERATOR")).thenReturn(Set.of(moderator));
        jdbc.sql("UPDATE failed_event SET status = 'GIVEN_UP', closed_at = now() WHERE status = 'OPEN'").update();
        jdbc.sql("DELETE FROM notification WHERE status = 'FAILED'").update();
        waits("review-service", "reviews", 3, Instant.now());
        waits("review-service", "reviews", 9, Instant.now().minus(Duration.ofHours(3))); // counted before, arrives later
        waits("catalog-service", "activities", 0, Instant.now());
        waits("booking-service", "dates-in-doubt", 2, Instant.now().minus(Duration.ofDays(2)));
        waits("identity-service", "provider-names", 1, Instant.now());
        await().atMost(Duration.ofSeconds(30)).until(() -> jdbc.sql("SELECT count(*) FROM waiting_work WHERE service <> 'notification-service'")
                .query(Long.class).single() == 4);
        when(staff.membersOf("MODERATOR")).thenThrow(new EmailSendException("identity-service is down"));
        digest.tell();
        doReturn(Set.of(moderator)).when(staff).membersOf("MODERATOR");
        digest.tell();
        digest.tell();
        delivery.sendWaiting();
        assertThat(sent).as("nothing waits for the others").extracting(Sent::to).containsExactly(moderator + "@example.test");
        assertThat(sentTo(moderator).text()).contains("Avis et réponses à vérifier : 3", "Nouveaux noms à vérifier : 1", "/backoffice/fr")
                .doesNotContain("Activités");

        jdbc.sql("UPDATE staff_digest SET sent_on = sent_on - 1").update();
        digest.tell();
        assertThat(emailStatus(moderator)).as("the next day").hasSize(2);
    }

    private void waits(String service, String work, int count, Instant at) {
        kafka.send("operations.waiting.v1", service + ":" + work, event("work.counted.v1", 1, at,
                "{\"service\":\"%s\",\"work\":\"%s\",\"count\":%d}".formatted(service, work, count)));
    }

    @Test
    void aSuspensionIsToldToWhoPaidUnlessTheBookingIsCancelled() {
        send(booking("booking.confirmed.v1", 2, "CONFIRMED", ""));
        send(booking("booking.in-doubt.v1", 2, "CONFIRMED", "")); // the booking itself did not change
        send(booking("booking.back-on.v1", 2, "CONFIRMED", ""));
        awaitMessages(traveler, Audience.TRAVELER, NotificationType.BOOKING_CONFIRMED, NotificationType.BOOKING_IN_DOUBT,
                NotificationType.BOOKING_BACK_ON);
        delivery.sendWaiting();
        assertThat(sent).filteredOn(one -> one.to().startsWith(traveler.toString())).hasSize(3);

        send(booking("booking.cancelled.v1", 3, "CANCELLED", ",\"cancelledBy\":\"SUPPORT\",\"refundAmount\":91000"));
        send(booking("booking.in-doubt.v1", 2, "CONFIRMED", ""));
        send(booking("booking.completed.v1", 4, "COMPLETED", ""));
        awaitMessages(traveler, Audience.TRAVELER, NotificationType.BOOKING_CONFIRMED, NotificationType.BOOKING_IN_DOUBT,
                NotificationType.BOOKING_BACK_ON, NotificationType.BOOKING_CANCELLED, NotificationType.REVIEW_REMINDER);
        assertThat(types(providerUser, Audience.PROVIDER)).doesNotContain(NotificationType.BOOKING_IN_DOUBT);
    }

    @Test
    void aProviderHearsAboutTheNameAndTheForgottenApplication() {
        identity("provider.name-accepted.v1", 2);
        identity("provider.name-refused.v1", 3);
        kafka.send("identity.provider.v1", provider.toString(), event("provider.application.reminder.v1", 3, Instant.now(),
                "{\"providerId\":\"%s\",\"userId\":\"%s\",\"documentsUntil\":\"2027-12-27T10:00:00Z\"}".formatted(provider, providerUser)));
        kafka.send("payment.provider.v1", provider.toString(), event("provider.payout-account-changed.v1", 1, Instant.now(), "{\"providerId\":\"" + provider + "\"}"));
        awaitMessages(providerUser, Audience.PROVIDER, NotificationType.PROVIDER_NAME_ACCEPTED, NotificationType.PROVIDER_NAME_REFUSED,
                NotificationType.PROVIDER_BANK_DETAILS_CHANGED,
                NotificationType.PROVIDER_DOCUMENTS_REMINDER);
        delivery.sendWaiting();
        assertThat(sent).hasSize(4).anySatisfy(one -> assertThat(one.email().text()).contains("décembre 2027"));
    }

    @Test
    void aProviderHearsAboutTheLicenceForTripsWithNights() {
        identity("provider.stays-changes-requested.v1", 2);
        identity("provider.stays-approved.v1", 3);
        identity("provider.stays-withdrawn.v1", 4);
        awaitMessages(providerUser, Audience.PROVIDER, NotificationType.PROVIDER_STAYS_CHANGES_REQUESTED, NotificationType.PROVIDER_STAYS_APPROVED,
                NotificationType.PROVIDER_STAYS_WITHDRAWN);
    }

    private void awaitProblem(String problem, int count) {
        await().atMost(Duration.ofSeconds(30)).until(() -> waiting(problem) == count);
    }

    private int waiting(String problem) {
        return jdbc.sql("SELECT COALESCE(sum(waiting), 0) FROM staff_alert WHERE problem = ?").param(problem).query(Integer.class).single();
    }

    @Override
    public Tools auditTools() {
        return new Tools(audit, jdbc, transactions);
    }

    @Override
    public FailedEventTools failedEventTools() {
        return new FailedEventTools(failedEvents, jdbc, "booking.booking.v1");
    }

    private static RequestPostProcessor as(UUID user) {
        return jwt().jwt(token -> token.subject(user.toString()));
    }

    private void aDayBeforeTheStart() {
        jdbc.sql("UPDATE booking_copy SET remind_at = now() - interval '1 minute' WHERE booking_id = ? AND remind_at IS NOT NULL").param(booking).update();
    }

    private void awaitMessages(UUID user, Audience audience, NotificationType... expected) {
        await().atMost(Duration.ofSeconds(30)).untilAsserted(() ->
                assertThat(types(user, audience)).containsExactlyInAnyOrder(expected));
    }

    private List<NotificationType> types(UUID user, Audience audience) {
        return notifications.getUserNotifications(user, audience, PageRequest.of(0, 20)).map(Notification::getType).getContent();
    }

    private List<String> emailStatus(UUID user) {
        return jdbc.sql("SELECT status FROM notification WHERE recipient_id = ? AND channel = 'EMAIL'").param(user)
                .query(String.class).list();
    }

    private Email sentTo(UUID user) {
        return sent.stream().filter(one -> one.to().startsWith(user.toString())).findFirst().orElseThrow().email();
    }

    private void send(String event) {
        kafka.send("booking.booking.v1", booking.toString(), event);
    }

    private void payment(String type) {
        kafka.send("payment.payment.v1", "p", event(type, 1, Instant.now(), """
                {"paymentId":"%s","bookingId":"%s","customerId":"%s","amount":45500,"currency":"TND"}"""
                .formatted(UUID.randomUUID(), UUID.randomUUID(), traveler)));
    }

    private void identity(String type, int version) {
        kafka.send("identity.provider.v1", provider.toString(), event(type, version, Instant.now(),
                "{\"providerId\":\"%s\",\"userId\":\"%s\",\"businessName\":\"B\",\"status\":\"ACTIVE\"}".formatted(provider, providerUser)));
    }

    private String booking(String type, int version, String status, String more) {
        return event(type, version, Instant.now(), bookingPayload(status, more));
    }

    private String bookingPayload(String status, String more) {
        return """
                {"bookingId":"%s","scheduleId":"%s","activityId":"%s","providerId":"%s","customerId":"%s","status":"%s",
                 "participantsCount":2,"totalAmount":91000,"currency":"TND","startAt":"%s","activityTitle":"Kayak","language":"ar"%s}
                """.formatted(booking, UUID.randomUUID(), UUID.randomUUID(), provider, traveler, status, start, more);
    }

    private static String event(String type, int version, Instant occurredAt, String payload) {
        return """
                {"eventId":"%s","eventType":"%s","schemaVersion":1,"occurredAt":"%s","aggregateId":"a","aggregateVersion":%d,
                 "payload":%s}
                """.formatted(UUID.randomUUID(), type, occurredAt, version, payload);
    }
}
