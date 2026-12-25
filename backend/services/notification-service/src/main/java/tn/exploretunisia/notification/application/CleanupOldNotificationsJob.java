package tn.exploretunisia.notification.application;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * Scheduled job that removes notifications older than the retention period.
 */
@Component
@ConditionalOnProperty(name = "etx.notification.cleanup-job.enabled", havingValue = "true", matchIfMissing = true)
public class CleanupOldNotificationsJob {

    private static final Logger log = LoggerFactory.getLogger(CleanupOldNotificationsJob.class);

    private final NotificationService notificationService;
    private final Duration retentionPeriod;

    public CleanupOldNotificationsJob(NotificationService notificationService,
                                      @org.springframework.beans.factory.annotation.Value("${etx.notification.retention-days:90}") int retentionDays) {
        this.notificationService = notificationService;
        this.retentionPeriod = Duration.ofDays(retentionDays);
    }

    @Scheduled(cron = "${etx.notification.cleanup-job.cron:0 0 2 * * ?}")
    public void execute() {
        try {
            int deleted = notificationService.cleanupOld(retentionPeriod);
            log.info("Cleanup job completed: {} old notifications deleted", deleted);
        } catch (Exception e) {
            log.error("Cleanup job failed", e);
        }
    }
}
