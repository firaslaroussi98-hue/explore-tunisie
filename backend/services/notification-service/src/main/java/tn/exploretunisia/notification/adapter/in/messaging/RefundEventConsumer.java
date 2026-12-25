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
 * Consumes refund lifecycle events and creates notifications.
 */
@Component
public class RefundEventConsumer {

    private static final Logger log = LoggerFactory.getLogger(RefundEventConsumer.class);

    private final NotificationService notificationService;
    private final BookingClient bookingClient;
    private final ObjectMapper objectMapper;

    public RefundEventConsumer(NotificationService notificationService,
                               BookingClient bookingClient,
                               ObjectMapper objectMapper) {
        this.notificationService = notificationService;
        this.bookingClient = bookingClient;
        this.objectMapper = objectMapper;
    }

    @KafkaListener(topics = "refund.completed.v1", groupId = "${spring.application.name}")
    public void onRefundCompleted(String message) {
        try {
            EventEnvelope<RefundEventPayload> envelope = read(message, new TypeReference<>() {});
            RefundEventPayload payload = envelope.payload();

            if (payload == null || payload.refundId() == null || payload.paymentId() == null) {
                log.warn("refund.completed.v1 missing required fields");
                return;
            }

            // We need to look up the booking from payment to get customerId
            UUID bookingId = bookingClient.getBookingIdFromPayment(payload.paymentId());
            if (bookingId == null) {
                log.warn("Could not resolve bookingId for payment {}", payload.paymentId());
                return;
            }

            UUID customerId = bookingClient.getCustomerId(bookingId);
            if (customerId == null) {
                log.warn("Could not resolve customerId for booking {}", bookingId);
                return;
            }

            Map<String, String> templateData = Map.of(
                    "refundId", payload.refundId(),
                    "amount", payload.amount(),
                    "currency", payload.currency()
            );

            notificationService.createNotification(customerId, NotificationType.REFUND_COMPLETED, templateData);
            log.info("Created REFUND_COMPLETED notification for customer {}", customerId);
        } catch (Exception e) {
            log.error("Failed to process refund.completed.v1 event", e);
            throw e;
        }
    }

    private <T> EventEnvelope<T> read(String message, TypeReference<EventEnvelope<T>> type) {
        try {
            return objectMapper.readValue(message, type);
        } catch (Exception e) {
            throw new IllegalArgumentException("Unreadable refund event", e);
        }
    }

    private record RefundEventPayload(
            String refundId,
            String paymentId,
            String amount,
            String currency,
            String status
    ) {}
}
