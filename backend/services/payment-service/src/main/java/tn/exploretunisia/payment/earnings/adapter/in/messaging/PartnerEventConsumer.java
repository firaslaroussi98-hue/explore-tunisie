package tn.exploretunisia.payment.earnings.adapter.in.messaging;

import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tn.exploretunisia.commons.event.EventEnvelope;
import tn.exploretunisia.payment.earnings.application.PartnerEarningsService;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.util.UUID;

/** Finance reads the names of the hotels they pay. */
@Component
class PartnerEventConsumer {

    private final PartnerEarningsService earnings;
    private final JsonMapper json;

    PartnerEventConsumer(PartnerEarningsService earnings, JsonMapper json) {
        this.earnings = earnings;
        this.json = json;
    }

    @KafkaListener(topics = "identity.partner.v1")
    void onPartnerChanged(String message) {
        EventEnvelope<Partner> event = json.readValue(message, new TypeReference<>() {
        });
        Partner partner = event.payload();
        if (event.eventId() == null || event.aggregateVersion() == null || partner == null || partner.partnerId() == null || partner.name() == null) {
            throw new IllegalArgumentException("Incomplete partner event " + event.eventId());
        }
        if ("partner.erased.v1".equals(event.eventType())) {
            earnings.partnerErased(event.eventId(), event.aggregateVersion(), partner.partnerId(), partner.name());
            return;
        }
        earnings.partnerChanged(event.eventId(), event.aggregateVersion(), partner.partnerId(), partner.name());
    }

    private record Partner(UUID partnerId, String name) {
    }
}
