package tn.exploretunisia.payment.shared.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tn.exploretunisia.commons.work.WaitingWork;

/** What the team is reminded of every morning. The same rows as in its lists. */
@Configuration
class WaitingWorkConfig {

    @Bean
    WaitingWork refundsWait() {
        return new WaitingWork("refunds", "SELECT count(*) FROM refund WHERE status IN ('FAILED', 'MANUAL_REQUIRED')");
    }

    @Bean
    WaitingWork paymentsWait() {
        return new WaitingWork("payments", "SELECT count(*) FROM payment_attempt WHERE attention_since IS NOT NULL");
    }
}
