package tn.exploretunisia.notification.shared.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tn.exploretunisia.commons.metrics.DatabaseGauge;

@Configuration
class MeasurementConfig {

    @Bean
    DatabaseGauge failedEmailsGauge() {
        return new DatabaseGauge("etx.emails.failed", "Emails that were given up and can be sent again",
                "SELECT count(*) FROM notification WHERE channel = 'EMAIL' AND status = 'FAILED'");
    }
}
