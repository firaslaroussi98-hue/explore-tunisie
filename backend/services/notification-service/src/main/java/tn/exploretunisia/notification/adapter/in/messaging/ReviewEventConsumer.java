package tn.exploretunisia.notification.adapter.in.messaging;

import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tn.exploretunisia.commons.event.EventEnvelope;
import tn.exploretunisia.notification.application.EventMessages;

import java.util.Objects;
import java.util.UUID;

@Component
public class ReviewEventConsumer {

    private final EventMessages messages;
    private final EventReader events;

    public ReviewEventConsumer(EventMessages messages, EventReader events) {
        this.messages = messages;
        this.events = events;
    }

    @KafkaListener(topics = "review.review.v1")
    public void onReviewChanged(String message) {
        EventEnvelope<Payload> event = events.read(message, Payload.class);
        Payload review = event.payload();
        messages.reviewChanged(EventReader.fact(event), review.providerId(), review.activityId(), review.activityTitle());
    }

    /** @param providerId empty for reviews from before milestone 9: nobody is told */
    private record Payload(UUID activityId, UUID providerId, String activityTitle) {
        private Payload {
            Objects.requireNonNull(activityId, "activityId");
        }
    }
}
