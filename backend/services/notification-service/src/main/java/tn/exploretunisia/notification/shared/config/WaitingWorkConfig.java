package tn.exploretunisia.notification.shared.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tn.exploretunisia.commons.work.WaitingWork;

/** What the team is reminded of every morning. The same rows as in its lists. */
@Configuration
class WaitingWorkConfig {

    @Bean
    WaitingWork failedEmailsWait() {
        return new WaitingWork("failed-emails", "SELECT count(*) FROM notification WHERE channel = 'EMAIL' AND status = 'FAILED'");
    }
}
