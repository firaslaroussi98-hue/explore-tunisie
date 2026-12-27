package tn.exploretunisia.payment.shared.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tn.exploretunisia.commons.metrics.DatabaseGauge;

@Configuration
class MeasurementConfig {

    @Bean
    DatabaseGauge refundsToHandleGauge() {
        return new DatabaseGauge("etx.refunds.to.handle", "Refunds that wait for finance",
                "SELECT count(*) FROM refund WHERE status IN ('FAILED', 'MANUAL_REQUIRED')");
    }
}
