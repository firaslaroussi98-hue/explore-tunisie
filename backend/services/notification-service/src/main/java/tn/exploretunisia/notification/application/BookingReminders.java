package tn.exploretunisia.notification.application;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tn.exploretunisia.notification.domain.BookingCopy;
import tn.exploretunisia.notification.domain.NotificationDetails;
import tn.exploretunisia.notification.domain.NotificationType;

import java.time.Clock;
import java.time.Instant;

/** Reminds travelers of a confirmed booking the day before, once. */
@Component
public class BookingReminders {

    private static final int BATCH = 100;

    private final Copies copies;
    private final NotificationService notifications;
    private final Clock clock;

    public BookingReminders(Copies copies, NotificationService notifications, Clock clock) {
        this.copies = copies;
        this.notifications = notifications;
        this.clock = clock;
    }

    /** The rest of a large batch follows at the next run. */
    @Transactional
    @Scheduled(fixedDelayString = "${etx.notification.reminder-interval-ms}")
    public void remind() {
        for (BookingCopy booking : copies.takeDueReminders(Instant.now(clock), BATCH)) {
            // Useless once it has started, so it is not sent after that.
            notifications.tell(booking.customerId(), NotificationType.BOOKING_REMINDER, booking.language(),
                    NotificationDetails.ofBooking(booking), booking.startAt());
        }
    }
}
