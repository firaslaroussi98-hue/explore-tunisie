package tn.exploretunisia.notification.application;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Scheduled job that retries failed notifications with exponential backoff.
 */
@Component
@ConditionalOnProperty(name = "etx.notification.retry-job.enabled", havingValue = "true", matchIfMissing = true)
public class RetryFailedNotificationsJob {

    private static final Logger log = LoggerFactory.getLogger(RetryFailedNotificationsJob.class);

    private final NotificationService notificationService;

    public RetryFailedNotificationsJob(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @Scheduled(fixedDelayString = "${etx.notification.retry-job.interval-ms:300000}",
               initialDelayString = "${etx.notification.retry-job.initial-delay-ms:60000}")
    public void execute() {
        try {
            int retried = notificationService.retryFailed();
            if (retried > 0) {
                log.info("Retry job completed: {} notifications retried", retried);
            }
        } catch (Exception e) {
            log.error("Retry job failed", e);
        }
    }
}
