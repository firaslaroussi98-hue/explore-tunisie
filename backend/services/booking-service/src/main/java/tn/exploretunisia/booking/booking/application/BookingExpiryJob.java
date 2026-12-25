package tn.exploretunisia.booking.booking.application;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Periodically releases capacity held by reservations whose payment window elapsed.
 * Disabled in tests via {@code etx.booking.expiry-job.enabled=false}.
 */
@Component
@ConditionalOnProperty(name = "etx.booking.expiry-job.enabled", havingValue = "true", matchIfMissing = true)
public class BookingExpiryJob {

    private static final Logger log = LoggerFactory.getLogger(BookingExpiryJob.class);

    private final BookingService bookingService;

    public BookingExpiryJob(BookingService bookingService) {
        this.bookingService = bookingService;
    }

    @Scheduled(fixedDelayString = "${etx.booking.expiry-job.interval-ms:60000}",
            initialDelayString = "${etx.booking.expiry-job.initial-delay-ms:30000}")
    public void expireHolds() {
        try {
            int expired = bookingService.expireDueHolds();
            if (expired > 0) {
                log.info("Expired {} booking hold(s)", expired);
            }
        } catch (Exception ex) {
            log.error("Booking hold expiry run failed", ex);
        }
    }
}
