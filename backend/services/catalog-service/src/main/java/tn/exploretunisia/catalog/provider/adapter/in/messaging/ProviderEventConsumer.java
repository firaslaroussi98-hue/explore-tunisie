package tn.exploretunisia.catalog.provider.adapter.in.messaging;

import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tn.exploretunisia.catalog.provider.application.ProviderDirectory;
import tn.exploretunisia.commons.event.EventEnvelope;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.util.UUID;

/** Every event of this topic carries the whole state, so its type does not matter here. */
@Component
public class ProviderEventConsumer {

    private final ProviderDirectory directory;
    private final JsonMapper json;

    public ProviderEventConsumer(ProviderDirectory directory, JsonMapper json) {
        this.directory = directory;
        this.json = json;
    }

    /** An unreadable event fails, so it ends in the list of failed events instead of being lost. */
    @KafkaListener(topics = "identity.provider.v1")
    public void onProviderChanged(String message) {
        EventEnvelope<Payload> event = json.readValue(message, new TypeReference<>() {
        });
        Payload provider = event.payload();
        if (event.eventId() == null || event.aggregateVersion() == null || provider == null
                || provider.providerId() == null || provider.businessName() == null || provider.status() == null) {
            throw new IllegalArgumentException("Incomplete provider event " + event.eventId());
        }
        directory.providerChanged(event.eventId(), provider.providerId(), event.aggregateVersion(),
                provider.businessName(), provider.status(), Boolean.TRUE.equals(provider.staysAllowed()));
    }

    /** @param staysAllowed missing in events from before trips with nights */
    private record Payload(UUID providerId, String businessName, String status, Boolean staysAllowed) {
    }
}
