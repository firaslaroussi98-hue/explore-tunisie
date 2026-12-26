package tn.exploretunisia.notification.adapter.in.messaging;

import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tn.exploretunisia.commons.event.EventEnvelope;
import tn.exploretunisia.notification.application.NotificationService;
import tn.exploretunisia.notification.domain.NotificationType;

import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/** Turns payment and refund events into traveler notifications. */
@Component
public class PaymentEventConsumer {

    private final NotificationService notifications;
    private final EventReader events;

    public PaymentEventConsumer(NotificationService notifications, EventReader events) {
        this.notifications = notifications;
        this.events = events;
    }

    @KafkaListener(topics = "payment.payment.v1")
    public void onPaymentChanged(String message) {
        EventEnvelope<PaymentPayload> event = events.read(message, PaymentPayload.class);
        switch (event.eventType()) {
            case "payment.succeeded.v1" -> notify(event, NotificationType.PAYMENT_SUCCEEDED);
            case "payment.failed.v1" -> notify(event, NotificationType.PAYMENT_FAILED);
            case "refund.completed.v1" -> notify(event, NotificationType.REFUND_COMPLETED);
            default -> {
                // The traveler sees the rest on the site; finance has its own list.
            }
        }
    }

    private void notify(EventEnvelope<PaymentPayload> event, NotificationType type) {
        PaymentPayload payment = event.payload();
        notifications.createNotification(event.eventId(), payment.customerId(), type, Map.of(
                "paymentId", payment.paymentId().toString(),
                "bookingId", Objects.toString(payment.bookingId(), ""),
                "refundId", Objects.toString(payment.refundId(), ""),
                "amount", Amounts.format(payment.amount(), payment.currency()),
                "currency", Objects.toString(payment.currency(), "")));
    }

    private record PaymentPayload(UUID paymentId, UUID bookingId, UUID refundId, UUID customerId, Long amount,
                                  String currency) {
        private PaymentPayload {
            Objects.requireNonNull(paymentId, "paymentId");
            Objects.requireNonNull(customerId, "customerId");
        }
    }
}
