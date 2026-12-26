package tn.exploretunisia.notification.adapter.in.messaging;

import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tn.exploretunisia.commons.event.EventEnvelope;
import tn.exploretunisia.notification.application.EventMessages;
import tn.exploretunisia.notification.application.EventMessages.Money;
import tn.exploretunisia.notification.domain.BookingCopy;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Component
public class BookingEventConsumer {

    private final EventMessages messages;
    private final EventReader events;

    public BookingEventConsumer(EventMessages messages, EventReader events) {
        this.messages = messages;
        this.events = events;
    }

    /** Every event carries the whole state, so each one is kept, also when it says nothing new to anybody. */
    @KafkaListener(topics = "booking.booking.v1")
    public void onBookingChanged(String message) {
        EventEnvelope<Payload> event = events.read(message, Payload.class);
        Payload booking = event.payload();
        messages.bookingChanged(EventReader.fact(event),
                new BookingCopy(booking.bookingId(), event.aggregateVersion(), booking.customerId(), booking.providerId(),
                        booking.scheduleId(), booking.activityTitle(), booking.language(), booking.startAt(),
                        booking.participantsCount(), booking.status()),
                new Money(booking.totalAmount(), booking.currency(), booking.refundAmount(), booking.cancelledBy()));
    }

    private record Payload(UUID bookingId, UUID scheduleId, UUID providerId, UUID customerId, String status,
                           Integer participantsCount, Long totalAmount, String currency, Instant startAt,
                           String activityTitle, String language, String cancelledBy, Long refundAmount) {
        private Payload {
            Objects.requireNonNull(bookingId, "bookingId");
            Objects.requireNonNull(scheduleId, "scheduleId");
            Objects.requireNonNull(providerId, "providerId");
            Objects.requireNonNull(customerId, "customerId");
            Objects.requireNonNull(status, "status");
            Objects.requireNonNull(participantsCount, "participantsCount");
            Objects.requireNonNull(totalAmount, "totalAmount");
            Objects.requireNonNull(currency, "currency");
            Objects.requireNonNull(startAt, "startAt");
        }
    }
}
