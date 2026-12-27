package tn.exploretunisia.notification.application;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionOperations;
import tn.exploretunisia.notification.domain.NotificationDetails;
import tn.exploretunisia.notification.domain.StaffProblem;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;

/**
 * Tells the team what needs a person: the first time at once, then together, so that an outage never sends a thousand
 * emails. An email only says what and how many; who and why is read after signing in.
 */
@Service
public class StaffAlerts {

    private static final Logger log = LoggerFactory.getLogger(StaffAlerts.class);
    private static final String LAST_RESORT = "ADMIN";

    private final StaffAlertBook book;
    private final StaffDirectory staff;
    private final NotificationService notifications;
    private final TransactionOperations transaction;
    private final Clock clock;
    private final Duration newsFor;

    StaffAlerts(StaffAlertBook book, StaffDirectory staff, NotificationService notifications, TransactionOperations transaction,
                Clock clock, @Value("${etx.notification.news-for}") Duration newsFor) {
        this.book = book;
        this.staff = staff;
        this.notifications = notifications;
        this.transaction = transaction;
        this.clock = clock;
        this.newsFor = newsFor;
    }

    /** In the transaction of what happened. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void report(StaffProblem problem) {
        book.add(problem);
    }

    @Transactional
    public void solved(StaffProblem problem) {
        book.solved(problem);
    }

    @Scheduled(fixedDelayString = "${etx.notification.staff-interval-ms}", initialDelayString = "${etx.notification.staff-interval-ms}")
    public void tell() {
        for (StaffProblem problem : StaffProblem.values()) {
            Instant now = Instant.now(clock);
            Instant toldBefore = now.minus(problem.atMostEvery());
            if (book.isDue(problem, toldBefore)) {
                try {
                    tell(problem, responsible(staff, problem.role()), toldBefore, now);
                } catch (EmailSendException ex) {
                    log.warn("The team is told of {} later: {}", problem, ex.getMessage());
                }
            }
        }
    }

    /** Somebody has to know: without anyone in that role, the administrators. */
    static Set<UUID> responsible(StaffDirectory staff, String role) {
        Set<UUID> members = staff.membersOf(role);
        return members.isEmpty() && !role.equals(LAST_RESORT) ? staff.membersOf(LAST_RESORT) : members;
    }

    private void tell(StaffProblem problem, Set<UUID> members, Instant toldBefore, Instant now) {
        if (members.isEmpty()) {
            log.error("Nobody can be told of {}: no administrator has a verified address", problem);
            return;
        }
        transaction.executeWithoutResult(status -> book.take(problem, toldBefore, now).ifPresent(count -> {
            NotificationDetails details = problem == StaffProblem.DISK_NEARLY_FULL ? NotificationDetails.none()
                    : NotificationDetails.ofCount(count);
            members.forEach(member -> notifications.tellStaff(member, problem.message(), details, now.plus(newsFor)));
        }));
    }
}
