package tn.exploretunisia.review.shared.client;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;
import tn.exploretunisia.review.review.domain.ReviewEligibility;

import java.time.Duration;
import java.util.UUID;

/**
 * RestTemplate client for verifying booking eligibility with the booking service.
 * Verifies that:
 * - The booking exists
 * - The booking status is COMPLETED
 * - The userId matches the booking's customerId
 */
@Component
public class BookingServiceClient {

    private static final Logger log = LoggerFactory.getLogger(BookingServiceClient.class);
    private static final String COMPLETED_STATUS = "COMPLETED";

    private final RestTemplate restTemplate;
    private final String bookingServiceUrl;

    public BookingServiceClient(RestTemplateBuilder builder,
                                @Value("${app.booking-service.url:http://localhost:8083}") String bookingServiceUrl,
                                @Value("${app.booking-service.connect-timeout-ms:2000}") int connectTimeoutMs,
                                @Value("${app.booking-service.read-timeout-ms:3000}") int readTimeoutMs) {
        this.bookingServiceUrl = bookingServiceUrl;
        this.restTemplate = builder
                .setConnectTimeout(Duration.ofMillis(connectTimeoutMs))
                .setReadTimeout(Duration.ofMillis(readTimeoutMs))
                .build();
    }

    /**
     * Verifies if a user is eligible to review a booking.
     * Checks:
     * 1. Booking exists
     * 2. Booking belongs to userId (customerId == userId)
     * 3. Booking status is COMPLETED
     */
    public ReviewEligibility checkEligibility(UUID bookingId, UUID userId) {
        String url = bookingServiceUrl + "/api/v1/bookings/" + bookingId;
        try {
            ResponseEntity<BookingDto> response = restTemplate.getForEntity(url, BookingDto.class);
            if (!response.getStatusCode().is2xxSuccessful() || response.getBody() == null) {
                return ReviewEligibility.ineligible(bookingId, userId, "Booking not found");
            }

            BookingDto booking = response.getBody();

            // 1. Verify user ownership
            if (!userId.equals(booking.customerId())) {
                log.warn("User {} attempted to review booking {} belonging to customer {}",
                        userId, bookingId, booking.customerId());
                return ReviewEligibility.ineligible(bookingId, userId, "Booking does not belong to the user");
            }

            // 2. Verify booking is completed
            if (!COMPLETED_STATUS.equalsIgnoreCase(booking.status())) {
                log.warn("User {} attempted to review booking {} with non-completed status: {}",
                        userId, bookingId, booking.status());
                return ReviewEligibility.ineligible(bookingId, userId,
                        "Only completed bookings can be reviewed. Current status: " + booking.status());
            }

            return ReviewEligibility.eligible(bookingId, userId, booking.activityId());

        } catch (HttpClientErrorException.NotFound ex) {
            log.warn("Booking {} not found", bookingId);
            return ReviewEligibility.ineligible(bookingId, userId, "Booking not found");
        } catch (HttpClientErrorException ex) {
            log.warn("HTTP error verifying booking {}: {}", bookingId, ex.getStatusCode());
            return ReviewEligibility.ineligible(bookingId, userId, "Booking verification failed: " + ex.getStatusCode());
        } catch (RestClientException ex) {
            log.error("Network or connection error communicating with booking service at {}", url, ex);
            return ReviewEligibility.ineligible(bookingId, userId, "Unable to communicate with booking service");
        } catch (Exception ex) {
            log.error("Unexpected error verifying booking {}", bookingId, ex);
            return ReviewEligibility.ineligible(bookingId, userId, "Unexpected error verifying booking");
        }
    }

    public record BookingDto(
            UUID id,
            UUID activityId,
            UUID customerId,
            String status
    ) {
    }
}
