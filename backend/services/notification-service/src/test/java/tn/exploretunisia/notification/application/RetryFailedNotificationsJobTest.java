package tn.exploretunisia.notification.application;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tn.exploretunisia.notification.adapter.out.persistence.NotificationRepository;
import tn.exploretunisia.notification.domain.Notification;
import tn.exploretunisia.notification.domain.NotificationChannel;
import tn.exploretunisia.notification.domain.NotificationStatus;
import tn.exploretunisia.notification.domain.NotificationType;

import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RetryFailedNotificationsJobTest {

    @Mock
    private NotificationRepository notificationRepository;

    @Mock
    private NotificationService notificationService;

    private RetryFailedNotificationsJob job;

    @BeforeEach
    void setUp() {
        job = new RetryFailedNotificationsJob(notificationRepository, notificationService);
    }

    @Test
    void shouldRetryFailedNotifications() {
        var notification1 = new Notification(
            "notif-1",
            "user-123",
            NotificationType.BOOKING_CONFIRMED,
            NotificationChannel.EMAIL,
            "user@example.com",
            "Subject 1",
            "Body 1",
            NotificationStatus.FAILED,
            null,
            1,
            Instant.now()
        );

        var notification2 = new Notification(
            "notif-2",
            "user-456",
            NotificationType.PAYMENT_SUCCEEDED,
            NotificationChannel.EMAIL,
            "user2@example.com",
            "Subject 2",
            "Body 2",
            NotificationStatus.FAILED,
            null,
            2,
            Instant.now()
        );

        when(notificationRepository.findFailedNotificationsWithRetryLimit(anyInt()))
            .thenReturn(List.of(notification1, notification2));

        job.retryFailedNotifications();

        verify(notificationService).retryNotification("notif-1");
        verify(notificationService).retryNotification("notif-2");
    }

    @Test
    void shouldNotRetryWhenNoFailedNotifications() {
        when(notificationRepository.findFailedNotificationsWithRetryLimit(anyInt()))
            .thenReturn(List.of());

        job.retryFailedNotifications();

        verify(notificationService, never()).retryNotification(any());
    }

    @Test
    void shouldContinueOnIndividualRetryFailure() {
        var notification1 = new Notification(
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
            Instant.now()
        );

        var notification2 = new Notification(
            "notif-2",
            "user-456",
            NotificationType.PAYMENT_SUCCEEDED,
            NotificationChannel.EMAIL,
            "user2@example.com",
            "Subject",
            "Body",
            NotificationStatus.FAILED,
            null,
            1,
            Instant.now()
        );

        when(notificationRepository.findFailedNotificationsWithRetryLimit(anyInt()))
            .thenReturn(List.of(notification1, notification2));

        doThrow(new RuntimeException("Retry failed")).when(notificationService).retryNotification("notif-1");

        job.retryFailedNotifications();

        // Should still attempt to retry the second notification
        verify(notificationService).retryNotification("notif-1");
        verify(notificationService).retryNotification("notif-2");
    }
}
