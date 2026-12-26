package tn.exploretunisia.payment.payment.adapter.in.scheduler;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import tn.exploretunisia.payment.payment.application.AttemptService;
import tn.exploretunisia.payment.payment.application.PaymentService;
import tn.exploretunisia.payment.payment.application.RefundService;

/** What nobody has to click for. Each step is on its own: one that fails does not stop the others or the next run. */
@Component
@ConditionalOnProperty(name = "etx.payment.jobs.enabled", havingValue = "true", matchIfMissing = true)
public class PaymentJobs {

    private static final Logger log = LoggerFactory.getLogger(PaymentJobs.class);

    private final PaymentService payments;
    private final AttemptService attempts;
    private final RefundService refunds;

    public PaymentJobs(PaymentService payments, AttemptService attempts, RefundService refunds) {
        this.payments = payments;
        this.attempts = attempts;
        this.refunds = refunds;
    }

    @Scheduled(fixedDelayString = "${etx.payment.jobs.interval-ms:10000}")
    public void run() {
        step("End unpaid payments", payments::expireDue);
        step("Ask about open attempts", attempts::checkDue);
        step("Send refunds", refunds::sendRequested);
    }

    private static void step(String name, Runnable action) {
        try {
            action.run();
        } catch (RuntimeException ex) {
            log.error("{}: failed, the next run tries again", name, ex);
        }
    }
}
