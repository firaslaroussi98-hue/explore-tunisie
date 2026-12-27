package tn.exploretunisia.payment.earnings.adapter.in.messaging;

import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tn.exploretunisia.commons.event.EventEnvelope;
import tn.exploretunisia.payment.earnings.application.EarningsService;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.util.UUID;

/** Finance reads the names of the providers they pay. */
@Component
public class ProviderEventConsumer {

    private final EarningsService earnings;
    private final JsonMapper json;

    public ProviderEventConsumer(EarningsService earnings, JsonMapper json) {
        this.earnings = earnings;
        this.json = json;
    }

    @KafkaListener(topics = "identity.provider.v1")
    public void onProviderChanged(String message) {
        EventEnvelope<Provider> event = json.readValue(message, new TypeReference<>() {
        });
        Provider provider = event.payload();
        if (event.eventId() == null || event.aggregateVersion() == null || provider == null || provider.providerId() == null
                || provider.businessName() == null) {
            throw new IllegalArgumentException("Incomplete provider event " + event.eventId());
        }
        if ("provider.erased.v1".equals(event.eventType())) {
            earnings.providerErased(event.eventId(), event.aggregateVersion(), provider.providerId(), provider.businessName());
            return;
        }
        earnings.providerChanged(event.eventId(), event.aggregateVersion(), provider.providerId(), provider.businessName());
    }

    private record Provider(UUID providerId, String businessName) {
    }
}
