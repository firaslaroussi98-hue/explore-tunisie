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

import java.util.Map;
import java.util.UUID;

/**
 * Consumes payment lifecycle events and creates notifications.
 * Note: Payment events don't include customerId, so we need to look it up from bookingId.
 */
@Component
public class PaymentEventConsumer {

    private static final Logger log = LoggerFactory.getLogger(PaymentEventConsumer.class);

    private final NotificationService notificationService;
    private final BookingClient bookingClient;
    private final ObjectMapper objectMapper;

    public PaymentEventConsumer(NotificationService notificationService,
                                BookingClient bookingClient,
                                ObjectMapper objectMapper) {
        this.notificationService = notificationService;
        this.bookingClient = bookingClient;
        this.objectMapper = objectMapper;
    }

    @KafkaListener(topics = "payment.succeeded.v1", groupId = "${spring.application.name}")
    public void onPaymentSucceeded(String message) {
        try {
            EventEnvelope<PaymentEventPayload> envelope = read(message, new TypeReference<>() {});
            PaymentEventPayload payload = envelope.payload();

            if (payload == null || payload.paymentId() == null || payload.bookingId() == null) {
                log.warn("payment.succeeded.v1 missing required fields");
                return;
            }

            UUID bookingId = UUID.fromString(payload.bookingId());
            UUID customerId = bookingClient.getCustomerId(bookingId);
            if (customerId == null) {
                log.warn("Could not resolve customerId for booking {}", payload.bookingId());
                return;
            }

            Map<String, String> templateData = Map.of(
                    "paymentId", payload.paymentId(),
                    "bookingId", payload.bookingId(),
                    "amount", payload.amount(),
                    "currency", payload.currency()
            );

            notificationService.createNotification(customerId, NotificationType.PAYMENT_SUCCEEDED, templateData);
            log.info("Created PAYMENT_SUCCEEDED notification for customer {}", customerId);
        } catch (Exception e) {
            log.error("Failed to process payment.succeeded.v1 event", e);
            throw e;
        }
    }

    @KafkaListener(topics = "payment.failed.v1", groupId = "${spring.application.name}")
    public void onPaymentFailed(String message) {
        try {
            EventEnvelope<PaymentEventPayload> envelope = read(message, new TypeReference<>() {});
            PaymentEventPayload payload = envelope.payload();

            if (payload == null || payload.paymentId() == null || payload.bookingId() == null) {
                log.warn("payment.failed.v1 missing required fields");
                return;
            }

            UUID bookingId = UUID.fromString(payload.bookingId());
            UUID customerId = bookingClient.getCustomerId(bookingId);
            if (customerId == null) {
                log.warn("Could not resolve customerId for booking {}", payload.bookingId());
                return;
            }

            Map<String, String> templateData = Map.of(
                    "paymentId", payload.paymentId(),
                    "bookingId", payload.bookingId()
            );

            notificationService.createNotification(customerId, NotificationType.PAYMENT_FAILED, templateData);
            log.info("Created PAYMENT_FAILED notification for customer {}", customerId);
        } catch (Exception e) {
            log.error("Failed to process payment.failed.v1 event", e);
            throw e;
        }
    }

    private <T> EventEnvelope<T> read(String message, TypeReference<EventEnvelope<T>> type) {
        try {
            return objectMapper.readValue(message, type);
        } catch (Exception e) {
            throw new IllegalArgumentException("Unreadable payment event", e);
        }
    }

    private record PaymentEventPayload(
            String paymentId,
            String bookingId,
            String amount,
            String currency,
            String status
    ) {}
}
