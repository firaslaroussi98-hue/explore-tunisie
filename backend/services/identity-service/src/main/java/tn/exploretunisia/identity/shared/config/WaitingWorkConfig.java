package tn.exploretunisia.identity.shared.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tn.exploretunisia.commons.work.WaitingWork;

/** What the team is reminded of every morning. The same rows as in its lists. */
@Configuration
class WaitingWorkConfig {

    @Bean
    WaitingWork applicationsWait() {
        return new WaitingWork("provider-applications", "SELECT count(*) FROM provider_application WHERE status = 'SUBMITTED'");
    }

    @Bean
    WaitingWork namesWait() {
        return new WaitingWork("provider-names", "SELECT count(*) FROM provider_profile WHERE proposed_name IS NOT NULL");
    }

    @Bean
    WaitingWork partnersWait() {
        return new WaitingWork("partners", "SELECT count(*) FROM partner_profile WHERE status = 'SUBMITTED'");
    }
}
