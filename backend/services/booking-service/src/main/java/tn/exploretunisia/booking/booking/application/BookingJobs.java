package tn.exploretunisia.booking.booking.application;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.function.IntSupplier;

/** What happens because time passes. Off in tests with {@code etx.booking.jobs.enabled=false}. */
@Component
@ConditionalOnProperty(name = "etx.booking.jobs.enabled", havingValue = "true", matchIfMissing = true)
public class BookingJobs {

    private static final Logger log = LoggerFactory.getLogger(BookingJobs.class);

    private final BookingService bookings;

    public BookingJobs(BookingService bookings) {
        this.bookings = bookings;
    }

    @Scheduled(fixedDelayString = "${etx.booking.jobs.expiry-interval-ms:20000}")
    public void expireHolds() {
        run("Expired unpaid bookings", bookings::expireDueHolds);
    }

    @Scheduled(fixedDelayString = "${etx.booking.jobs.completion-interval-ms:600000}")
    public void completeEnded() {
        run("Completed ended bookings", bookings::completeEndedBookings);
    }

    private static void run(String what, IntSupplier job) {
        try {
            int done = job.getAsInt();
            if (done > 0) {
                log.info("{}: {}", what, done);
            }
        } catch (RuntimeException ex) {
            log.error("{}: the run failed, the next one tries again", what, ex);
        }
    }
}
