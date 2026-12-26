package tn.exploretunisia.notification.application;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import tn.exploretunisia.commons.error.ResourceNotFoundException;
import tn.exploretunisia.commons.event.ProcessedEvents;
import tn.exploretunisia.notification.adapter.out.email.MockEmailSender;

import tn.exploretunisia.notification.domain.Notification;
import tn.exploretunisia.notification.domain.NotificationChannel;
import tn.exploretunisia.notification.domain.NotificationStatus;
import tn.exploretunisia.notification.domain.NotificationType;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith({MockitoExtension.class, OutputCaptureExtension.class})
class NotificationServiceTest {

    private static final Instant NOW = Instant.parse("2026-11-07T14:00:00Z");
    private static final UUID USER = UUID.randomUUID();

    @Mock
    private NotificationRepository repository;
    @Mock
    private EmailSender emailSender;
    @Mock
    private UserEmailResolver emails;

    @Mock
    private ProcessedEvents processed;

    private NotificationService service;

    @BeforeEach
    void setUp() {
        service = new NotificationService(repository, emailSender, new EmailTemplateEngine(), emails,
                processed, Clock.fixed(NOW, ZoneOffset.UTC), 3, Duration.ofMinutes(5));
    }

    @Test
    void sendsAnEmail() {
        Notification email = stored(NotificationChannel.EMAIL);
        when(emails.resolveEmail(USER)).thenReturn("traveler@example.test");

        service.sendNotification(email.getId());

        verify(emailSender).send("traveler@example.test", "Subject", "Body");
        assertThat(email.getStatus()).isEqualTo(NotificationStatus.SENT);
    }

    @Test
    void retriesWithBackoffThenGivesUp() {
        Notification email = stored(NotificationChannel.EMAIL);
        when(emails.resolveEmail(USER)).thenReturn("traveler@example.test");
        doThrow(new EmailSendException("SMTP down")).when(emailSender).send(any(), any(), any());

        service.sendNotification(email.getId());
        assertThat(email.getNextRetryAt()).isEqualTo(NOW.plus(Duration.ofMinutes(5)));
        service.sendNotification(email.getId());
        assertThat(email.getNextRetryAt()).isEqualTo(NOW.plus(Duration.ofMinutes(10)));
        service.sendNotification(email.getId());
        service.sendNotification(email.getId());

        assertThat(email.getStatus()).isEqualTo(NotificationStatus.FAILED);
    }

    @Test
    void anEmailWithoutAKnownAddressIsNeverReportedAsSent() {
        NotificationService withRealResolver = new NotificationService(repository, emailSender,
                new EmailTemplateEngine(), new UserEmailResolver(), processed, Clock.fixed(NOW, ZoneOffset.UTC), 3,
                Duration.ofMinutes(5));
        Notification email = stored(NotificationChannel.EMAIL);

        withRealResolver.sendNotification(email.getId());

        verifyNoInteractions(emailSender);
        assertThat(email.getStatus()).isEqualTo(NotificationStatus.RETRYING);
    }

    /** Every type raised by an event consumer needs a template, or the event is dead-lettered. */
    @ParameterizedTest
    @EnumSource(value = NotificationType.class, names = "REVIEW_REMINDER", mode = EnumSource.Mode.EXCLUDE)
    void everyEventTypeHasATemplate(NotificationType type) {
        lenient().when(repository.findById(any())).thenReturn(Optional.empty());

        UUID event = UUID.randomUUID();
        when(processed.isNew(event)).thenReturn(true, false);

        service.createNotification(event, USER, type, Map.of());
        service.createNotification(event, USER, type, Map.of());

        verify(repository, times(2)).save(any()); // e-mail and in-app, once
    }

    @Test
    void someoneElsesNotificationLooksMissing() {
        Notification notification = stored(NotificationChannel.IN_APP);

        assertThatThrownBy(() -> service.markAsRead(notification.getId(), UUID.randomUUID()))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThat(notification.getReadAt()).isNull();
    }

    private Notification stored(NotificationChannel channel) {
        Notification notification = Notification.create(USER, NotificationType.BOOKING_CONFIRMED, channel,
                "Subject", "Body", NOW);
        when(repository.findById(notification.getId())).thenReturn(Optional.of(notification));
        return notification;
    }

    @Test
    void aMissingNotificationIsNotFoundLikeSomeoneElses() {
        assertThatThrownBy(() -> service.markAsRead(UUID.randomUUID(), USER))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    /** The booking service decides whether a paid booking is confirmed: a late payment is refunded. */
    @Test
    void thePaymentMessageDoesNotPromiseAConfirmedBooking() {
        assertThat(new EmailTemplateEngine().render(NotificationType.PAYMENT_SUCCEEDED, Map.of()).toLowerCase())
                .doesNotContain("confirmed");
    }

    @Test
    void anAddressIsNeverLogged(CapturedOutput output) {
        Notification email = stored(NotificationChannel.EMAIL);
        when(emails.resolveEmail(USER)).thenReturn("traveler@example.test");
        service = new NotificationService(repository, new MockEmailSender(), new EmailTemplateEngine(), emails,
                processed, Clock.fixed(NOW, ZoneOffset.UTC), 3, Duration.ofMinutes(5));

        service.sendNotification(email.getId());

        assertThat(output.getAll()).contains(email.getId().toString()).doesNotContain("traveler@example.test");
    }
}
