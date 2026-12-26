package tn.exploretunisia.notification;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import tn.exploretunisia.notification.application.NotificationService;
import tn.exploretunisia.notification.domain.Notification;
import tn.exploretunisia.notification.domain.NotificationType;
import tn.exploretunisia.testsupport.TestInfrastructure;

import java.time.Duration;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/** A payment event published to a real Kafka ends up as a stored notification. */
@SpringBootTest
@ActiveProfiles("test")
@Tag("integration")
class NotificationServiceIT {

    @DynamicPropertySource
    static void infrastructure(DynamicPropertyRegistry registry) {
        TestInfrastructure.postgres(registry);
        TestInfrastructure.kafka(registry);
    }

    @Autowired
    private KafkaTemplate<String, String> kafka;
    @Autowired
    private NotificationService notifications;

    @Test
    void everyEventIsToldOnce() {
        UUID customer = UUID.randomUUID();
        String failed = """
                {"eventId":"%s","eventType":"payment.failed.v1","schemaVersion":1,"occurredAt":"2026-11-07T14:00:00Z",
                 "aggregateId":"a","payload":{"paymentId":"%s","bookingId":"%s","customerId":"%s"}}
                """.formatted(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), customer);
        String confirmed = """
                {"eventId":"%s","eventType":"booking.confirmed.v1","schemaVersion":1,"occurredAt":"2026-11-07T14:00:00Z",
                 "aggregateId":"a","payload":{"bookingId":"%s","customerId":"%s","totalAmount":50000,"currency":"TND"}}
                """.formatted(UUID.randomUUID(), UUID.randomUUID(), customer);
        for (int i = 0; i < 2; i++) { // Kafka may deliver an event twice
            kafka.send("payment.payment.v1", "a", failed);
            kafka.send("booking.booking.v1", "a", confirmed);
        }
        kafka.send("booking.booking.v1", "a", confirmed.replaceFirst("\"eventId\":\"[^\"]+", "\"eventId\":\"" + UUID.randomUUID())
                .replace("booking.confirmed.v1", "booking.cancelled.v1"));

        await().atMost(Duration.ofSeconds(30)).untilAsserted(() ->
                assertThat(notifications.getUserNotifications(customer, PageRequest.of(0, 10)).getContent())
                        .extracting(Notification::getType).containsExactlyInAnyOrder(NotificationType.PAYMENT_FAILED,
                                NotificationType.BOOKING_CONFIRMED, NotificationType.BOOKING_CANCELLED));
    }
}
