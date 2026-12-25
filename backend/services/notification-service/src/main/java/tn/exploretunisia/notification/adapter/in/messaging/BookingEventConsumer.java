package tn.exploretunisia.notification.adapter.in.messaging;

import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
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

    @KafkaListener(topics = "booking.confirmed.v1")
    public void onBookingConfirmed(String message) {
        BookingPayload booking = events.payload(message, BookingPayload.class);
        notifications.createNotification(booking.customerId(), NotificationType.BOOKING_CONFIRMED, Map.of(
                "bookingId", booking.bookingId().toString(),
                "activityId", Objects.toString(booking.activityId(), ""),
                "totalAmount", Amounts.format(booking.totalAmount(), booking.currency()),
                "currency", Objects.toString(booking.currency(), "")));
    }

    @KafkaListener(topics = "booking.cancelled.v1")
    public void onBookingCancelled(String message) {
        BookingPayload booking = events.payload(message, BookingPayload.class);
        notifications.createNotification(booking.customerId(), NotificationType.BOOKING_CANCELLED, Map.of(
                "bookingId", booking.bookingId().toString(),
                "reason", Objects.toString(booking.reason(), "Booking was cancelled")));
    }

    private record BookingPayload(UUID bookingId, UUID activityId, UUID customerId, Long totalAmount,
                                  String currency, String reason) {
        private BookingPayload {
            Objects.requireNonNull(bookingId, "bookingId");
            Objects.requireNonNull(customerId, "customerId");
        }
    }
}
