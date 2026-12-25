package tn.exploretunisia.booking.integration.catalog;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.UUID;

/**
 * Minimal projection of a catalog activity needed by booking-service. Unknown fields
 * are ignored so catalog can evolve without breaking this contract.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record ActivitySnapshot(
        UUID id,
        UUID providerId,
        String title,
        String status,
        int minParticipants,
        int maxParticipants,
        Long priceAmount,
        String priceCurrency
) {
}
