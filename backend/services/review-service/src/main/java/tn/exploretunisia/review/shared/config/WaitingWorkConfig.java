package tn.exploretunisia.review.shared.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tn.exploretunisia.commons.work.WaitingWork;

/** What the team is reminded of every morning. The same rows as in its lists. */
@Configuration
class WaitingWorkConfig {

    @Bean
    WaitingWork reviewsWait() {
        return new WaitingWork("reviews", """
                SELECT count(*) FROM review
                 WHERE moderation_status = 'PENDING' OR moderation_status = 'APPROVED' AND reply_status = 'PENDING'""");
    }

    @Bean
    WaitingWork reportsWait() {
        return new WaitingWork("review-reports", """
                SELECT count(DISTINCT r.id) FROM review r JOIN review_report p ON p.review_id = r.id
                 WHERE r.moderation_status = 'APPROVED' AND p.status = 'OPEN' AND (p.target = 'REVIEW' OR r.reply_status = 'APPROVED')""");
    }
}
