package tn.exploretunisia.booking.shared.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tn.exploretunisia.booking.statistics.adapter.out.persistence.BookingFigures;
import tn.exploretunisia.commons.work.WaitingWork;

/** What the team is reminded of every morning. The same rows as in its lists. */
@Configuration
class WaitingWorkConfig {

    @Bean
    WaitingWork datesInDoubtWait() {
        return new WaitingWork("dates-in-doubt", "SELECT count(DISTINCT b.schedule_id)" + BookingFigures.ENDANGERED);
    }
}
