package tn.exploretunisia.catalog.rating.adapter.in.messaging;

import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tn.exploretunisia.catalog.rating.application.RatingDirectory;
import tn.exploretunisia.commons.event.EventEnvelope;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.util.UUID;

/** Every event of this topic carries the whole state, so its type does not matter here. */
@Component
public class ReviewEventConsumer {

    private final RatingDirectory directory;
    private final JsonMapper json;

    public ReviewEventConsumer(RatingDirectory directory, JsonMapper json) {
        this.directory = directory;
        this.json = json;
    }

    /** An unreadable event fails, so it ends in the list of failed events instead of being lost. */
    @KafkaListener(topics = "review.review.v1")
    public void onReviewChanged(String message) {
        EventEnvelope<Payload> event = json.readValue(message, new TypeReference<>() {
        });
        Payload review = event.payload();
        boolean visible = review != null && "APPROVED".equals(review.status());
        if (event.eventId() == null || event.aggregateVersion() == null || review == null || review.reviewId() == null
                || review.activityId() == null || review.status() == null || visible && review.rating() == null) {
            throw new IllegalArgumentException("Incomplete review event " + event.eventId());
        }
        directory.reviewChanged(event.eventId(), review.reviewId(), event.aggregateVersion(), review.activityId(),
                review.rating(), visible);
    }

    private record Payload(UUID reviewId, UUID activityId, Integer rating, String status) {
    }
}
