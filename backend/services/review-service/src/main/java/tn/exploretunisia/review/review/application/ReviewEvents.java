package tn.exploretunisia.review.review.application;

import org.slf4j.MDC;
import org.springframework.stereotype.Component;
import tn.exploretunisia.commons.event.EventEnvelope;
import tn.exploretunisia.commons.outbox.OutboxRecorder;
import tn.exploretunisia.commons.web.CorrelationIdFilter;
import tn.exploretunisia.review.review.application.event.ReviewEventPayload;
import tn.exploretunisia.review.review.application.event.ReviewEventTypes;
import tn.exploretunisia.review.review.domain.Review;

@Component
class ReviewEvents {

    private final OutboxRecorder outbox;

    ReviewEvents(OutboxRecorder outbox) {
        this.outbox = outbox;
    }

    /** @param review as it was just saved, with its new version */
    void publish(String type, Review review) {
        String id = review.getId().toString();
        outbox.record(ReviewEventTypes.TOPIC, "Review", id, EventEnvelope.of(type, 1, id, review.getVersion(),
                MDC.get(CorrelationIdFilter.MDC_KEY), ReviewEventPayload.of(review)));
    }
}
