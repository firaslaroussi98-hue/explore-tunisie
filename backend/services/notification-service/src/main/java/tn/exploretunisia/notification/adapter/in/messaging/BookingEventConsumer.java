package tn.exploretunisia.notification.adapter.in.messaging;

import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tn.exploretunisia.commons.event.EventEnvelope;
import tn.exploretunisia.notification.application.NotificationService;
import tn.exploretunisia.notification.domain.NotificationType;

import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/** Turns booking events into traveler notifications. */
@Component
public class BookingEventConsumer {

    private final NotificationService notifications;
    private final EventReader events;

    public BookingEventConsumer(NotificationService notifications, EventReader events) {
        this.notifications = notifications;
        this.events = events;
    }

    @KafkaListener(topics = "booking.booking.v1")
    public void onBookingChanged(String message) {
        EventEnvelope<BookingPayload> event = events.read(message, BookingPayload.class);
        BookingPayload booking = event.payload();
        switch (event.eventType()) {
            case "booking.confirmed.v1" -> notifications.createNotification(event.eventId(), booking.customerId(),
                    NotificationType.BOOKING_CONFIRMED, Map.of(
                            "bookingId", booking.bookingId().toString(),
                            "activityId", Objects.toString(booking.activityId(), ""),
                            "totalAmount", Amounts.format(booking.totalAmount(), booking.currency()),
                            "currency", Objects.toString(booking.currency(), "")));
            case "booking.cancelled.v1" -> notifications.createNotification(event.eventId(), booking.customerId(),
                    NotificationType.BOOKING_CANCELLED, Map.of(
                            "bookingId", booking.bookingId().toString(),
                            "reason", Objects.toString(booking.reason(), "Booking was cancelled"),
                            "refund", refund(booking)));
            default -> {
                // The traveler sees the other changes on the site.
            }
        }
    }

    private static String refund(BookingPayload booking) {
        if (booking.refundAmount() == null) {
            return "The booking was not paid yet when it was cancelled. If you did pay, you get all of it back.";
        }
        return booking.refundAmount() == 0 ? "Under the cancellation terms of this booking, nothing is returned."
                : "You are getting %s %s back.".formatted(Amounts.format(booking.refundAmount(), booking.currency()), booking.currency());
    }

    private record BookingPayload(UUID bookingId, UUID activityId, UUID customerId, Long totalAmount,
                                  String currency, Long refundAmount, String reason) {
        private BookingPayload {
            Objects.requireNonNull(bookingId, "bookingId");
            Objects.requireNonNull(customerId, "customerId");
        }
    }
}
