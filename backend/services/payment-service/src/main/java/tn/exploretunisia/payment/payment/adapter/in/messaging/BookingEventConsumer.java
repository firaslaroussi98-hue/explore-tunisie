package tn.exploretunisia.payment.payment.adapter.in.messaging;

import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tn.exploretunisia.commons.event.EventEnvelope;
import tn.exploretunisia.payment.earnings.domain.Referral;
import tn.exploretunisia.payment.earnings.domain.Sale;
import tn.exploretunisia.payment.payment.application.PaymentService;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.util.UUID;

/** A booking's events arrive in order on one topic. An unreadable one fails, so it ends in the list of failed events. */
@Component
public class BookingEventConsumer {

    private final PaymentService payments;
    private final JsonMapper json;

    public BookingEventConsumer(PaymentService payments, JsonMapper json) {
        this.payments = payments;
        this.json = json;
    }

    @KafkaListener(topics = "booking.booking.v1")
    public void onBookingChanged(String message) {
        EventEnvelope<Booking> event = json.readValue(message, new TypeReference<>() {
        });
        Booking booking = event.payload();
        if (event.eventType() == null || booking == null || booking.bookingId() == null) {
            throw new IllegalArgumentException("Incomplete booking event " + event.eventId());
        }
        switch (event.eventType()) {
            case "booking.created.v1" -> {
                // The payment ends with the hold; later the places may belong to someone else.
                if (booking.customerId() == null || booking.totalAmount() == null || booking.currency() == null
                        || booking.holdExpiresAt() == null) {
                    throw new IllegalArgumentException("Incomplete booking event " + event.eventId());
                }
                payments.bookingCreated(booking.bookingId(), booking.customerId(), booking.totalAmount(),
                        booking.currency(), booking.holdExpiresAt());
            }
            case "booking.cancelled.v1" -> {
                // Without an amount nobody had paid when it was cancelled.
                if (booking.refundAmount() == null) {
                    payments.bookingCancelled(booking.bookingId());
                } else {
                    payments.paidBookingCancelled(booking.bookingId(), booking.refundAmount(), booking.sale());
                }
            }
            case "booking.completed.v1", "booking.no-show.v1" -> payments.bookingFinished(booking.bookingId(), booking.sale());
            case "booking.refund-required.v1" -> payments.bookingCannotBeHonoured(booking.bookingId());
            default -> {
                // Nothing to pay or to give back.
            }
        }
    }

    private record Booking(UUID bookingId, UUID customerId, Long totalAmount, String currency, Instant holdExpiresAt,
                           UUID providerId, UUID scheduleId, Instant startAt, Long refundAmount,
                           UUID partnerId, UUID activityId, String activityTitle) {

        Sale sale() {
            return new Sale(providerId, scheduleId, startAt, partnerId == null ? null : new Referral(partnerId, activityId, activityTitle));
        }
    }
}
