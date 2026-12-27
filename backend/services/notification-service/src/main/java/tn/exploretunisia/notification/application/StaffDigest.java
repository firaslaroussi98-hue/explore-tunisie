package tn.exploretunisia.notification.application;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionOperations;
import tn.exploretunisia.commons.work.WaitingWorkCounter;
import tn.exploretunisia.notification.domain.NotificationDetails;
import tn.exploretunisia.notification.domain.NotificationType;
import tn.exploretunisia.notification.domain.StaffWork;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;

/** Once a day, one email for each part of the team: what waits for it, and how many. Without work there is no email. */
@Component
public class StaffDigest {

    private static final Logger log = LoggerFactory.getLogger(StaffDigest.class);
    private static final ZoneId TUNISIA = ZoneId.of("Africa/Tunis");

    private final WaitingWorkBook book;
    private final WaitingWorkCounter own;
    private final StaffDirectory staff;
    private final NotificationService notifications;
    private final TransactionOperations transaction;
    private final Clock clock;
    private final LocalTime after;
    private final Duration newsFor;

    StaffDigest(WaitingWorkBook book, WaitingWorkCounter own, StaffDirectory staff, NotificationService notifications,
                TransactionOperations transaction, Clock clock, @Value("${etx.notification.digest-after}") String after,
                @Value("${etx.notification.news-for}") Duration newsFor) {
        this.book = book;
        this.own = own;
        this.staff = staff;
        this.notifications = notifications;
        this.transaction = transaction;
        this.clock = clock;
        this.after = LocalTime.parse(after);
        this.newsFor = newsFor;
    }

    @Scheduled(fixedDelayString = "${etx.notification.digest-interval-ms}", initialDelayString = "${etx.notification.digest-interval-ms}")
    public void tell() {
        ZonedDateTime now = clock.instant().atZone(TUNISIA);
        if (now.toLocalTime().isBefore(after)) {
            return;
        }
        LocalDate today = now.toLocalDate();
        // This service sends no events, so it counts its own when it is needed.
        own.count().forEach(count -> book.save(count.service(), StaffWork.of(count.work()), count.count(), now.toInstant()));
        Map<String, Map<String, Integer>> byRole = new TreeMap<>();
        book.countedSince(today.atStartOfDay(TUNISIA).toInstant()).forEach((work, waiting) ->
                byRole.computeIfAbsent(work.role(), role -> new LinkedHashMap<>()).put(work.name(), waiting));
        byRole.forEach((role, work) -> {
            if (!book.isTold(role, today)) {
                try {
                    tell(role, work, today, now.toInstant());
                } catch (EmailSendException ex) {
                    log.warn("{} is told of its work later: {}", role, ex.getMessage());
                }
            }
        });
    }

    private void tell(String role, Map<String, Integer> work, LocalDate today, Instant now) {
        Set<UUID> members = StaffAlerts.responsible(staff, role);
        if (members.isEmpty()) {
            log.error("Nobody can be told of the work for {}: no administrator has a verified address", role);
            return;
        }
        transaction.executeWithoutResult(status -> {
            if (book.markTold(role, today)) {
                members.forEach(member -> notifications.tellStaff(member, NotificationType.STAFF_WORK_WAITING,
                        NotificationDetails.ofWork(work), now.plus(newsFor)));
            }
        });
    }
}
