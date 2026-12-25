package tn.exploretunisia.payment.payment.adapter.in.scheduler;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import tn.exploretunisia.payment.payment.application.PaymentService;

@Component
@ConditionalOnProperty(name = "etx.payment.expiry-job.enabled", havingValue = "true", matchIfMissing = true)
public class PaymentExpiryJob {

    private static final Logger log = LoggerFactory.getLogger(PaymentExpiryJob.class);

    private final PaymentService payments;

    public PaymentExpiryJob(PaymentService payments) {
        this.payments = payments;
    }

    @Scheduled(fixedDelayString = "${etx.payment.expiry-job.interval-ms:60000}",
            initialDelayString = "${etx.payment.expiry-job.initial-delay-ms:30000}")
    public void expirePendingPayments() {
        try {
            int expired = payments.expireDuePayments();
            if (expired > 0) {
                log.info("Expired {} unpaid payment(s)", expired);
            }
        } catch (RuntimeException ex) {
            // Never let one failed sweep stop the scheduler; the next run retries.
            log.error("Payment expiry sweep failed", ex);
        }
    }
}
