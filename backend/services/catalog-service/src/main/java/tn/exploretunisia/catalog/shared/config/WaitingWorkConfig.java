package tn.exploretunisia.catalog.shared.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tn.exploretunisia.commons.work.WaitingWork;

/** What the team is reminded of every morning. The same rows as in its lists. */
@Configuration
class WaitingWorkConfig {

    @Bean
    WaitingWork activitiesWait() {
        return new WaitingWork("activities", "SELECT count(*) FROM activity_revision WHERE status = 'PENDING_REVIEW'");
    }
}
