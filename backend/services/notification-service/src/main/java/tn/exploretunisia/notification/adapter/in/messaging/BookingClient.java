package tn.exploretunisia.notification.adapter.in.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Client for querying booking information. In production, this would call the booking-service API.
 * For now, we use a simplified approach that caches booking data from events.
 */
@Component
public class BookingClient {

    private static final Logger log = LoggerFactory.getLogger(BookingClient.class);

    // TODO: Implement proper HTTP client to booking-service internal API
    // For now, we'll use a simple cache that gets populated from booking events

    private final BookingDataCache cache;

    public BookingClient(BookingDataCache cache) {
        this.cache = cache;
    }

    public UUID getCustomerId(UUID bookingId) {
        return cache.getCustomerId(bookingId);
    }

    public UUID getBookingIdFromPayment(String paymentId) {
        // TODO: Call payment-service internal API to get bookingId
        // For now, return null - this would require internal APIs to be implemented
        log.warn("getBookingIdFromPayment not implemented for paymentId: {}", paymentId);
        return null;
    }
}
