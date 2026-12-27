package tn.exploretunisia.notification.adapter.in.messaging;

import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tn.exploretunisia.commons.kafka.FailedEventAlert;
import tn.exploretunisia.notification.application.EventMessages;

/** What went wrong in the other services. */
@Component
class FailureEventConsumer {

    private final EventMessages messages;
    private final EventReader events;

    FailureEventConsumer(EventMessages messages, EventReader events) {
        this.messages = messages;
        this.events = events;
    }

    @KafkaListener(topics = FailedEventAlert.TOPIC)
    void onFailure(String message) {
        messages.somethingFailed(EventReader.fact(events.read(message, FailedEventAlert.Payload.class)));
    }
}
