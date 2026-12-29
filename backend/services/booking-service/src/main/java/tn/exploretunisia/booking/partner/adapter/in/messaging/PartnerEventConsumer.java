package tn.exploretunisia.booking.partner.adapter.in.messaging;

import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tn.exploretunisia.booking.partner.application.Referrals;
import tn.exploretunisia.commons.event.EventEnvelope;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.util.UUID;

/** Every event of this topic carries the whole state, so its type does not matter here. */
@Component
class PartnerEventConsumer {

    private final Referrals referrals;
    private final JsonMapper json;

    PartnerEventConsumer(Referrals referrals, JsonMapper json) {
        this.referrals = referrals;
        this.json = json;
    }

    /** An unreadable event fails, so it ends in the list of failed events instead of being lost. */
    @KafkaListener(topics = "identity.partner.v1")
    void onPartnerChanged(String message) {
        EventEnvelope<Partner> event = json.readValue(message, new TypeReference<>() {
        });
        Partner partner = event.payload();
        if (event.eventId() == null || event.aggregateVersion() == null || partner == null
                || partner.partnerId() == null || partner.userId() == null || partner.status() == null) {
            throw new IllegalArgumentException("Incomplete partner event " + event.eventId());
        }
        referrals.partnerChanged(event.eventId(), event.aggregateVersion(), partner.partnerId(), partner.userId(), partner.code(),
                partner.status());
    }

    private record Partner(UUID partnerId, UUID userId, String code, String status) {
    }
}
