package tn.exploretunisia.notification.application;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionOperations;
import tn.exploretunisia.notification.domain.StaffProblem;

import java.io.File;

/**
 * History is never deleted, so the disk fills up one day. In production everything runs on one server, and Docker shows
 * each container the disk that also holds the databases.
 */
@Component
public class DiskWatch {

    private static final Logger log = LoggerFactory.getLogger(DiskWatch.class);

    private final StaffAlerts alerts;
    private final TransactionOperations transaction;
    private final File disk;
    private final int warnBelow;

    DiskWatch(StaffAlerts alerts, TransactionOperations transaction, @Value("${etx.disk.path}") File disk,
              @Value("${etx.disk.warn-below-percent}") int warnBelow) {
        this.alerts = alerts;
        this.transaction = transaction;
        this.disk = disk;
        this.warnBelow = warnBelow;
    }

    @Scheduled(fixedDelayString = "${etx.disk.interval-ms}", initialDelayString = "${etx.disk.interval-ms}")
    public void look() {
        long total = disk.getTotalSpace();
        if (total == 0) {
            log.error("The free space of {} cannot be read", disk);
            return;
        }
        long free = 100 * disk.getUsableSpace() / total;
        if (free < warnBelow) {
            log.error("Only {} % of the disk is free", free);
            transaction.executeWithoutResult(status -> alerts.report(StaffProblem.DISK_NEARLY_FULL));
        } else {
            alerts.solved(StaffProblem.DISK_NEARLY_FULL);
        }
    }
}
