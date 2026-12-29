package tn.exploretunisia.booking.activity.adapter.in.messaging;

import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tn.exploretunisia.booking.activity.application.ActivityDirectory;
import tn.exploretunisia.booking.activity.domain.ActivityCopy;
import tn.exploretunisia.booking.activity.domain.PickupPlace;
import tn.exploretunisia.commons.event.EventEnvelope;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;
import java.util.UUID;

/** Every event of these topics carries the whole state, so its type does not matter here, except for a rejection. */
@Component
public class CatalogEventConsumer {

    private final ActivityDirectory directory;
    private final JsonMapper json;

    public CatalogEventConsumer(ActivityDirectory directory, JsonMapper json) {
        this.directory = directory;
        this.json = json;
    }

    /** An unreadable event fails, so it ends in the list of failed events instead of being lost. */
    @KafkaListener(topics = "catalog.activity.v1")
    public void onActivityChanged(String message) {
        EventEnvelope<Activity> event = json.readValue(message, new TypeReference<>() {
        });
        if ("activity.rejected.v1".equals(event.eventType())) {
            return; // what can be booked stays as it is
        }
        Activity activity = event.payload();
        if (event.eventId() == null || event.aggregateVersion() == null || activity == null
                || activity.activityId() == null || activity.providerId() == null || activity.status() == null
                || activity.title() == null || activity.durationMinutes() == null || activity.minParticipants() == null
                || activity.maxParticipants() == null || activity.priceAmount() == null
                || activity.priceCurrency() == null) {
            throw new IllegalArgumentException("Incomplete activity event " + event.eventId());
        }
        directory.activityChanged(event.eventId(), event.aggregateVersion(), new ActivityCopy(activity.activityId(),
                activity.providerId(), activity.status(), activity.title(), activity.durationMinutes(),
                activity.minParticipants(), activity.maxParticipants(), activity.priceAmount(),
                activity.priceCurrency(), activity.cancellationPolicy(), false,
                activity.nights() == null ? 0 : activity.nights(), activity.bookingNoticeHours(), activity.pickup()));
    }

    @KafkaListener(topics = "identity.provider.v1")
    public void onProviderChanged(String message) {
        EventEnvelope<Provider> event = json.readValue(message, new TypeReference<>() {
        });
        Provider provider = event.payload();
        if (event.eventId() == null || event.aggregateVersion() == null || provider == null
                || provider.providerId() == null || provider.status() == null) {
            throw new IllegalArgumentException("Incomplete provider event " + event.eventId());
        }
        directory.providerChanged(event.eventId(), event.aggregateVersion(), provider.providerId(), provider.status(),
                Boolean.TRUE.equals(provider.staysAllowed()));
    }

    /** The last three are missing in events from before trips with nights. */
    private record Activity(UUID activityId, UUID providerId, String status, String title, Integer durationMinutes,
                            Integer minParticipants, Integer maxParticipants, Long priceAmount, String priceCurrency,
                            String cancellationPolicy, Integer nights, Integer bookingNoticeHours, List<PickupPlace> pickup) {
    }

    private record Provider(UUID providerId, String status, Boolean staysAllowed) {
    }
}
