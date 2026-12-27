package tn.exploretunisia.notification.adapter.in.messaging;

import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tn.exploretunisia.commons.event.EventEnvelope;
import tn.exploretunisia.notification.application.EventMessages;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Component
public class AccountEventConsumer {

    /** @param language and restorableUntil only when it was closed */
    private record Payload(UUID userId, String language, Instant restorableUntil) {

        private Payload {
            Objects.requireNonNull(userId, "userId");
        }
    }

    private final EventMessages messages;
    private final EventReader events;

    public AccountEventConsumer(EventMessages messages, EventReader events) {
        this.messages = messages;
        this.events = events;
    }

    @KafkaListener(topics = "identity.account.v1")
    public void onAccountChanged(String message) {
        EventEnvelope<Payload> event = events.read(message, Payload.class);
        Payload account = event.payload();
        messages.accountChanged(EventReader.fact(event), account.userId(), event.aggregateVersion(), account.language(),
                account.restorableUntil());
    }
}
