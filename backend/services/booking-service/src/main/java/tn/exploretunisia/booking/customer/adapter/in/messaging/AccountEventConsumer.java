package tn.exploretunisia.booking.customer.adapter.in.messaging;

import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tn.exploretunisia.booking.customer.application.CustomerClosing;
import tn.exploretunisia.commons.event.EventEnvelope;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.util.UUID;

@Component
public class AccountEventConsumer {

    private record Account(UUID userId) {
    }

    private final CustomerClosing customers;
    private final JsonMapper json;

    public AccountEventConsumer(CustomerClosing customers, JsonMapper json) {
        this.customers = customers;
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
            case "account.closed.v1" -> customers.closed(event.eventId(), user, event.aggregateVersion());
            case "account.restored.v1" -> customers.restored(event.eventId(), user, event.aggregateVersion());
            case "account.erased.v1" -> customers.erased(event.eventId(), user, event.aggregateVersion());
            default -> throw new IllegalArgumentException("Unknown account event " + event.eventType());
        }
    }
}
