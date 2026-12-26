package tn.exploretunisia.notification.adapter.in.messaging;

import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tn.exploretunisia.commons.event.EventEnvelope;
import tn.exploretunisia.notification.application.EventMessages;

import java.util.Objects;
import java.util.UUID;

@Component
public class PaymentEventConsumer {

    private final EventMessages messages;
    private final EventReader events;

    public PaymentEventConsumer(EventMessages messages, EventReader events) {
        this.messages = messages;
        this.events = events;
    }

    @KafkaListener(topics = "payment.payment.v1")
    public void onPaymentChanged(String message) {
        EventEnvelope<Payload> event = events.read(message, Payload.class);
        Payload payment = event.payload();
        messages.paymentChanged(EventReader.fact(event), payment.customerId(), payment.bookingId(), payment.amount(),
                payment.currency());
    }

    private record Payload(UUID bookingId, UUID customerId, Long amount, String currency) {
        private Payload {
            Objects.requireNonNull(bookingId, "bookingId");
            Objects.requireNonNull(customerId, "customerId");
            Objects.requireNonNull(amount, "amount");
            Objects.requireNonNull(currency, "currency");
        }
    }
}
