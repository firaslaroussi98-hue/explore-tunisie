package tn.exploretunisia.notification.adapter.in.messaging;

import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Simple in-memory cache for booking data extracted from events.
 * This avoids the need for immediate inter-service calls.
 */
@Component
public class BookingDataCache {

    private final Map<UUID, UUID> bookingToCustomer = new ConcurrentHashMap<>();

    public void put(UUID bookingId, UUID customerId) {
        bookingToCustomer.put(bookingId, customerId);
    }

    public UUID getCustomerId(UUID bookingId) {
        return bookingToCustomer.get(bookingId);
    }
}
