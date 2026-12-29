package tn.exploretunisia.notification.adapter.in.messaging;

import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tn.exploretunisia.commons.event.EventEnvelope;
import tn.exploretunisia.notification.application.EventMessages;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/** What staff decide about a provider, about their activities and about a partner. */
@Component
public class ProviderEventConsumer {

    private final EventMessages messages;
    private final EventReader events;

    public ProviderEventConsumer(EventMessages messages, EventReader events) {
        this.messages = messages;
        this.events = events;
    }

    @KafkaListener(topics = "identity.provider.v1")
    public void onProviderChanged(String message) {
        EventEnvelope<Provider> event = events.read(message, Provider.class);
        messages.providerChanged(EventReader.fact(event), event.payload().providerId(), event.aggregateVersion(),
                event.payload().userId(), event.payload().documentsUntil());
    }

    /** What the team decides, and a change of the bank details: both name the person. */
    @KafkaListener(topics = {"identity.partner.v1", "payment.partner.v1"})
    public void onPartnerChanged(String message) {
        EventEnvelope<Partner> event = events.read(message, Partner.class);
        messages.partnerChanged(EventReader.fact(event), event.payload().userId());
    }

    /** The only event of this topic. */
    @KafkaListener(topics = "payment.provider.v1")
    public void onBankDetailsChanged(String message) {
        EventEnvelope<Money> event = events.read(message, Money.class);
        messages.bankDetailsChanged(EventReader.fact(event), event.payload().providerId());
    }

    @KafkaListener(topics = "catalog.activity.v1")
    public void onActivityChanged(String message) {
        EventEnvelope<Activity> event = events.read(message, Activity.class);
        Activity activity = event.payload();
        messages.activityChanged(EventReader.fact(event), activity.providerId(), activity.activityId(), activity.title());
    }

    private record Provider(UUID providerId, UUID userId, Instant documentsUntil) {
        private Provider {
            Objects.requireNonNull(providerId, "providerId");
            Objects.requireNonNull(userId, "userId");
        }
    }

    private record Partner(UUID userId) {
        private Partner {
            Objects.requireNonNull(userId, "userId");
        }
    }

    private record Money(UUID providerId) {
        private Money {
            Objects.requireNonNull(providerId, "providerId");
        }
    }

    private record Activity(UUID activityId, UUID providerId, String title) {
        private Activity {
            Objects.requireNonNull(activityId, "activityId");
            Objects.requireNonNull(providerId, "providerId");
        }
    }
}
