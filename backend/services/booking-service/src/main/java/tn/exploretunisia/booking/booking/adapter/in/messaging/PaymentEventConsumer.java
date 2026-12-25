package tn.exploretunisia.booking.booking.adapter.in.messaging;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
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

    private static final Logger log = LoggerFactory.getLogger(PaymentEventConsumer.class);

    private final BookingService bookings;
    private final ObjectMapper objectMapper;

    public PaymentEventConsumer(BookingService bookings, ObjectMapper objectMapper) {
        this.bookings = bookings;
        this.objectMapper = objectMapper;
    }

    @KafkaListener(topics = "payment.succeeded.v1", groupId = "${spring.application.name}")
    public void onPaymentSucceeded(String message) {
        PaymentPayload payload = read(message);
        bookings.confirm(payload.bookingId(), "payment succeeded: " + payload.paymentId());
        log.info("Confirmed booking {} after verified payment {}", payload.bookingId(), payload.paymentId());
    }

    @KafkaListener(topics = "payment.failed.v1", groupId = "${spring.application.name}")
    public void onPaymentFailed(String message) {
        PaymentPayload payload = read(message);
        bookings.failPayment(payload.bookingId(), "payment failed: " + payload.paymentId());
        log.info("Booking {} marked payment-failed for payment {}", payload.bookingId(), payload.paymentId());
    }

    private PaymentPayload read(String message) {
        try {
            EventEnvelope<PaymentPayload> envelope = objectMapper.readValue(message,
                    new TypeReference<EventEnvelope<PaymentPayload>>() {
                    });
            PaymentPayload payload = envelope.payload();
            if (payload == null || payload.paymentId() == null || payload.bookingId() == null) {
                throw new IllegalArgumentException("Payment event is missing required identifiers");
            }
            return payload;
        } catch (Exception e) {
            throw new IllegalArgumentException("Unreadable payment event", e);
        }
    }

    private record PaymentPayload(
            UUID paymentId,
            UUID bookingId,
            String amount,
            String currency,
            String status
    ) {
    }
}
