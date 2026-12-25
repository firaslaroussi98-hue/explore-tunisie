package tn.exploretunisia.notification.adapter.in.messaging;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tn.exploretunisia.commons.event.EventEnvelope;
import tn.exploretunisia.notification.application.NotificationService;
import tn.exploretunisia.notification.domain.NotificationType;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/**
 * Consumes booking lifecycle events and creates notifications.
 */
@Component
public class BookingEventConsumer {

    private static final Logger log = LoggerFactory.getLogger(BookingEventConsumer.class);

    private final NotificationService notificationService;
    private final ObjectMapper objectMapper;

    public BookingEventConsumer(NotificationService notificationService, ObjectMapper objectMapper) {
        this.notificationService = notificationService;
        this.objectMapper = objectMapper;
    }

    @KafkaListener(topics = "booking.confirmed.v1", groupId = "${spring.application.name}")
    public void onBookingConfirmed(String message) {
        try {
            EventEnvelope<BookingEventPayload> envelope = read(message, new TypeReference<>() {});
            BookingEventPayload payload = envelope.payload();

            if (payload == null || payload.bookingId() == null || payload.customerId() == null) {
                log.warn("booking.confirmed.v1 missing required fields");
                return;
            }

            Map<String, String> templateData = Map.of(
                    "bookingId", payload.bookingId().toString(),
                    "activityId", payload.activityId() != null ? payload.activityId().toString() : "",
                    "totalAmount", payload.totalAmount() != null ? payload.totalAmount().toPlainString() : "",
                    "currency", payload.currency() != null ? payload.currency() : ""
            );

            notificationService.createNotification(payload.customerId(), NotificationType.BOOKING_CONFIRMED, templateData);
            log.info("Created BOOKING_CONFIRMED notification for customer {}", payload.customerId());
        } catch (Exception e) {
            log.error("Failed to process booking.confirmed.v1 event", e);
            throw e;
        }
    }

    @KafkaListener(topics = "booking.cancelled.v1", groupId = "${spring.application.name}")
    public void onBookingCancelled(String message) {
        try {
            EventEnvelope<BookingEventPayload> envelope = read(message, new TypeReference<>() {});
            BookingEventPayload payload = envelope.payload();

            if (payload == null || payload.bookingId() == null || payload.customerId() == null) {
                log.warn("booking.cancelled.v1 missing required fields");
                return;
            }

            Map<String, String> templateData = Map.of(
                    "bookingId", payload.bookingId().toString(),
                    "reason", payload.reason() != null ? payload.reason() : "Booking was cancelled"
            );

            notificationService.createNotification(payload.customerId(), NotificationType.BOOKING_CANCELLED, templateData);
            log.info("Created BOOKING_CANCELLED notification for customer {}", payload.customerId());
        } catch (Exception e) {
            log.error("Failed to process booking.cancelled.v1 event", e);
            throw e;
        }
    }

    private <T> EventEnvelope<T> read(String message, TypeReference<EventEnvelope<T>> type) {
        try {
            return objectMapper.readValue(message, type);
        } catch (Exception e) {
            throw new IllegalArgumentException("Unreadable booking event", e);
        }
    }

    private record BookingEventPayload(
            UUID bookingId,
            UUID scheduleId,
            UUID activityId,
            UUID providerId,
            UUID customerId,
            String status,
            Integer participantsCount,
            BigDecimal totalAmount,
            String currency,
            Instant holdExpiresAt,
            String reason
    ) {}
}
