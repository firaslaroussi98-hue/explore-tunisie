package tn.exploretunisia.review.review.adapter.in.messaging;

import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tn.exploretunisia.commons.event.EventEnvelope;
import tn.exploretunisia.review.review.application.ReviewArchive;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.util.UUID;

@Component
public class AccountEventConsumer {

    private record Account(UUID userId) {
    }

    private final ReviewArchive archive;
    private final JsonMapper json;

    public AccountEventConsumer(ReviewArchive archive, JsonMapper json) {
        this.archive = archive;
        this.json = json;
    }

    /** An unreadable event fails, so it ends in the list of failed events instead of being lost. */
    @KafkaListener(topics = "identity.account.v1")
    public void onAccountChanged(String message) {
        EventEnvelope<Account> event = json.readValue(message, new TypeReference<>() {
        });
        if (event.eventId() == null || event.eventType() == null || event.aggregateVersion() == null || event.payload() == null
                || event.payload().userId() == null) {
            throw new IllegalArgumentException("Incomplete account event " + event.eventId());
        }
        UUID user = event.payload().userId();
        switch (event.eventType()) {
            case "account.closed.v1" -> archive.accountClosed(event.eventId(), user, event.aggregateVersion());
            case "account.restored.v1" -> archive.accountRestored(event.eventId(), user, event.aggregateVersion());
            case "account.erased.v1" -> archive.accountErased(event.eventId(), user, event.aggregateVersion());
            default -> throw new IllegalArgumentException("Unknown account event " + event.eventType());
        }
    }
}
