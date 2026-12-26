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

    @KafkaListener(topics = "payment.succeeded.v1")
    public void onPaymentSucceeded(String message) {
        EventEnvelope<PaymentPayload> event = read(message);
        bookings.paymentSucceeded(event.eventId(), event.payload().bookingId(),
                "payment succeeded: " + event.payload().paymentId());
    }

    @KafkaListener(topics = "payment.failed.v1")
    public void onPaymentFailed(String message) {
        EventEnvelope<PaymentPayload> event = read(message);
        bookings.paymentFailed(event.eventId(), event.payload().bookingId(),
                "payment failed: " + event.payload().paymentId());
    }

    private EventEnvelope<PaymentPayload> read(String message) {
        EventEnvelope<PaymentPayload> event = json.readValue(message, new TypeReference<>() {
        });
        if (event.eventId() == null || event.payload() == null || event.payload().paymentId() == null
                || event.payload().bookingId() == null) {
            throw new IllegalArgumentException("Incomplete payment event " + event.eventId());
        }
        return event;
    }

    private record PaymentPayload(UUID paymentId, UUID bookingId) {
    }
}
