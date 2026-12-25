package tn.exploretunisia.payment.payment.adapter.in.messaging;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tn.exploretunisia.commons.event.EventEnvelope;
import tn.exploretunisia.payment.payment.application.PaymentService;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Translates booking lifecycle events into payment use cases. The payment service owns its
 * own state; it does not read the booking database.
 */
@Component
public class BookingEventConsumer {

    private static final Logger log = LoggerFactory.getLogger(BookingEventConsumer.class);
    private static final long DEFAULT_CHECKOUT_WINDOW_SECONDS = 900;

    private final PaymentService payments;
    private final ObjectMapper objectMapper;

    public BookingEventConsumer(PaymentService payments, ObjectMapper objectMapper) {
        this.payments = payments;
        this.objectMapper = objectMapper;
    }

    @KafkaListener(topics = "booking.created.v1", groupId = "${spring.application.name}")
    public void onBookingCreated(String message) {
        EventEnvelope<BookingCreatedPayload> envelope = read(message, new TypeReference<>() {
        });
        BookingCreatedPayload payload = envelope.payload();
        if (payload == null || payload.bookingId() == null || payload.customerId() == null
                || payload.totalAmount() == null || payload.currency() == null) {
            throw new IllegalArgumentException("booking.created.v1 is missing required payment fields");
        }
        // The payment must expire no later than the booking's capacity hold, otherwise a
        // late success could arrive after the hold has been released.
        Instant expiresAt = payload.holdExpiresAt();
        if (expiresAt == null) {
            expiresAt = envelope.occurredAt() == null
                    ? Instant.now().plusSeconds(DEFAULT_CHECKOUT_WINDOW_SECONDS)
                    : envelope.occurredAt().plusSeconds(DEFAULT_CHECKOUT_WINDOW_SECONDS);
        }
        payments.onBookingCreated(payload.bookingId(), payload.customerId(), payload.totalAmount(),
                payload.currency(), expiresAt);
        log.debug("Created payment for booking {}", payload.bookingId());
    }

    @KafkaListener(topics = "booking.cancelled.v1", groupId = "${spring.application.name}")
    public void onBookingCancelled(String message) {
        EventEnvelope<BookingCancelledPayload> envelope = read(message, new TypeReference<>() {
        });
        BookingCancelledPayload payload = envelope.payload();
        if (payload == null || payload.bookingId() == null) {
            throw new IllegalArgumentException("booking.cancelled.v1 is missing bookingId");
        }
        payments.onBookingCancelled(payload.bookingId(), payload.reason());
        log.debug("Handled cancellation for booking {}", payload.bookingId());
    }

    @KafkaListener(topics = "booking.refund-required.v1", groupId = "${spring.application.name}")
    public void onBookingRefundRequired(String message) {
        EventEnvelope<BookingCancelledPayload> envelope = read(message, new TypeReference<>() {
        });
        BookingCancelledPayload payload = envelope.payload();
        if (payload == null || payload.bookingId() == null) {
            throw new IllegalArgumentException("booking.refund-required.v1 is missing bookingId");
        }
        payments.onBookingRefundRequired(payload.bookingId(), payload.reason());
        log.debug("Requested refund for late payment on booking {}", payload.bookingId());
    }

    private <T> EventEnvelope<T> read(String message, TypeReference<EventEnvelope<T>> type) {
        try {
            return objectMapper.readValue(message, type);
        } catch (Exception e) {
            throw new IllegalArgumentException("Unreadable booking event", e);
        }
    }

    private record BookingCreatedPayload(
            UUID bookingId,
            UUID customerId,
            BigDecimal totalAmount,
            String currency,
            Instant holdExpiresAt
    ) {
    }

    private record BookingCancelledPayload(
            UUID bookingId,
            String reason
    ) {
    }
}
