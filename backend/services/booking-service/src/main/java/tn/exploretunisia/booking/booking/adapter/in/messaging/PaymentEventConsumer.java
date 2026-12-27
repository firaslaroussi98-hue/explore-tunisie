package tn.exploretunisia.booking.booking.adapter.in.messaging;

import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tn.exploretunisia.booking.booking.application.BookingService;
import tn.exploretunisia.commons.event.EventEnvelope;

import java.util.UUID;

/**
 * Booking reacts to verified payment outcomes. The payment event is the only trigger that
 * confirms a booking; a frontend redirect is never trusted.
 */
@Component
public class PaymentEventConsumer {

    private final BookingService bookings;
    private final JsonMapper json;

    public PaymentEventConsumer(BookingService bookings, JsonMapper json) {
        this.bookings = bookings;
        this.json = json;
    }

    /** A payment's events arrive in order on one topic. An unreadable one ends in the list of failed events. */
    @KafkaListener(topics = "payment.payment.v1")
    public void onPaymentChanged(String message) {
        EventEnvelope<PaymentPayload> event = read(message);
        PaymentPayload payment = event.payload();
        switch (event.eventType()) {
            case "payment.succeeded.v1" -> bookings.paymentSucceeded(event.eventId(), payment.bookingId(),
                    "payment succeeded: " + payment.paymentId());
            case "payment.failed.v1" -> bookings.paymentFailed(event.eventId(), payment.bookingId(),
                    "payment failed: " + payment.paymentId());
            default -> {
                // Refunds and the end of the time do not change a booking.
            }
        }
    }

    private EventEnvelope<PaymentPayload> read(String message) {
        EventEnvelope<PaymentPayload> event = json.readValue(message, new TypeReference<>() {
        });
        if (event.eventId() == null || event.eventType() == null || event.payload() == null || event.payload().paymentId() == null
                || event.payload().bookingId() == null) {
            throw new IllegalArgumentException("Incomplete payment event " + event.eventId());
        }
        return event;
    }

    private record PaymentPayload(UUID paymentId, UUID bookingId) {
    }
}
