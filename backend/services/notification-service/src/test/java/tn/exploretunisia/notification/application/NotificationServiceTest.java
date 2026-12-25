package tn.exploretunisia.notification.application;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tn.exploretunisia.notification.adapter.out.email.EmailSendException;
import tn.exploretunisia.notification.adapter.out.email.EmailSender;
import tn.exploretunisia.notification.adapter.out.persistence.NotificationRepository;
import tn.exploretunisia.notification.domain.Notification;
import tn.exploretunisia.notification.domain.NotificationChannel;
import tn.exploretunisia.notification.domain.NotificationStatus;
import tn.exploretunisia.notification.domain.NotificationType;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

    @Mock
    private NotificationRepository notificationRepository;

    @Mock
    private EmailSender emailSender;

    @Mock
    private UserEmailResolver emailResolver;

    @Mock
    private EmailTemplateEngine templateEngine;

    private Clock clock;
    private NotificationService notificationService;

    @BeforeEach
    void setUp() {
        clock = Clock.fixed(Instant.parse("2026-11-07T14:00:00Z"), ZoneOffset.UTC);
        notificationService = new NotificationService(
            notificationRepository,
            emailSender,
            emailResolver,
            templateEngine,
            clock
        );
    }

    @Test
    void shouldSendEmailNotification() throws EmailSendException {
        var userId = "user-123";
        var email = "user@example.com";
        var subject = "Booking Confirmed";
        var body = "Your booking has been confirmed.";

        when(emailResolver.resolveEmail(userId)).thenReturn(Optional.of(email));
        doNothing().when(emailSender).send(email, subject, body);

        notificationService.sendNotification(
            userId,
            NotificationType.BOOKING_CONFIRMED,
            NotificationChannel.EMAIL,
            subject,
            body
        );

        verify(emailSender).send(email, subject, body);

        var captor = ArgumentCaptor.forClass(Notification.class);
        verify(notificationRepository).save(captor.capture());

        var notification = captor.getValue();
        assertThat(notification.userId()).isEqualTo(userId);
        assertThat(notification.status()).isEqualTo(NotificationStatus.SENT);
        assertThat(notification.recipient()).isEqualTo(email);
    }

    @Test
    void shouldMarkNotificationAsFailedOnError() throws EmailSendException {
        var userId = "user-123";
        var email = "user@example.com";

        when(emailResolver.resolveEmail(userId)).thenReturn(Optional.of(email));
        doThrow(new EmailSendException("SMTP connection failed"))
            .when(emailSender).send(any(), any(), any());

        notificationService.sendNotification(
            userId,
            NotificationType.BOOKING_CONFIRMED,
            NotificationChannel.EMAIL,
            "Subject",
            "Body"
        );

        var captor = ArgumentCaptor.forClass(Notification.class);
        verify(notificationRepository).save(captor.capture());

        var notification = captor.getValue();
        assertThat(notification.status()).isEqualTo(NotificationStatus.FAILED);
        assertThat(notification.retryCount()).isEqualTo(1);
    }

    @Test
    void shouldSkipNotificationWhenEmailNotFound() {
        var userId = "user-123";

        when(emailResolver.resolveEmail(userId)).thenReturn(Optional.empty());

        notificationService.sendNotification(
            userId,
            NotificationType.BOOKING_CONFIRMED,
            NotificationChannel.EMAIL,
            "Subject",
            "Body"
        );

        verify(emailSender, never()).send(any(), any(), any());
        verify(notificationRepository, never()).save(any());
    }

    @Test
    void shouldRetryFailedNotification() throws EmailSendException {
        var notification = new Notification(
            "notif-1",
            "user-123",
            NotificationType.BOOKING_CONFIRMED,
            NotificationChannel.EMAIL,
            "user@example.com",
            "Subject",
            "Body",
            NotificationStatus.FAILED,
            null,
            1,
            Instant.now(clock)
        );

        when(notificationRepository.findById("notif-1")).thenReturn(Optional.of(notification));
        doNothing().when(emailSender).send(any(), any(), any());

        notificationService.retryNotification("notif-1");

        verify(emailSender).send("user@example.com", "Subject", "Body");

        var captor = ArgumentCaptor.forClass(Notification.class);
        verify(notificationRepository).save(captor.capture());

        var updated = captor.getValue();
        assertThat(updated.status()).isEqualTo(NotificationStatus.SENT);
        assertThat(updated.sentAt()).isNotNull();
    }

    @Test
    void shouldIncrementRetryCountOnRetryFailure() throws EmailSendException {
        var notification = new Notification(
            "notif-1",
            "user-123",
            NotificationType.BOOKING_CONFIRMED,
            NotificationChannel.EMAIL,
            "user@example.com",
            "Subject",
            "Body",
            NotificationStatus.FAILED,
            null,
            1,
            Instant.now(clock)
        );

        when(notificationRepository.findById("notif-1")).thenReturn(Optional.of(notification));
        doThrow(new EmailSendException("Still failing"))
            .when(emailSender).send(any(), any(), any());

        notificationService.retryNotification("notif-1");

        var captor = ArgumentCaptor.forClass(Notification.class);
        verify(notificationRepository).save(captor.capture());

        var updated = captor.getValue();
        assertThat(updated.status()).isEqualTo(NotificationStatus.FAILED);
        assertThat(updated.retryCount()).isEqualTo(2);
    }

    @Test
    void shouldUseTemplateEngineForBookingConfirmation() throws EmailSendException {
        var userId = "user-123";
        var email = "user@example.com";
        var bookingData = """
            {"bookingId": "booking-123", "activityName": "Desert Safari"}
            """;

        when(emailResolver.resolveEmail(userId)).thenReturn(Optional.of(email));
        when(templateEngine.renderBookingConfirmation(any())).thenReturn("Rendered email body");
        doNothing().when(emailSender).send(any(), any(), any());

        notificationService.sendBookingConfirmation(userId, bookingData);

        verify(templateEngine).renderBookingConfirmation(bookingData);
        verify(emailSender).send(eq(email), any(), eq("Rendered email body"));
    }
}
