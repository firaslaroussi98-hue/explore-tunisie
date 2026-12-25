package tn.exploretunisia.notification;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.KafkaContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;
import tn.exploretunisia.notification.adapter.out.persistence.NotificationRepository;
import tn.exploretunisia.notification.application.NotificationService;
import tn.exploretunisia.notification.domain.NotificationChannel;
import tn.exploretunisia.notification.domain.NotificationStatus;
import tn.exploretunisia.notification.domain.NotificationType;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * End-to-end integration test with Testcontainers for Notification Service.
 * Runs during `mvn verify`, not `mvn test`.
 */
@SpringBootTest
@ActiveProfiles("test")
@Tag("integration")
class NotificationServiceIT {

    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");
    static final KafkaContainer KAFKA = new KafkaContainer(DockerImageName.parse("confluentinc/cp-kafka:7.6.1"));

    static {
        POSTGRES.start();
        KAFKA.start();
    }

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("spring.kafka.bootstrap-servers", KAFKA::getBootstrapServers);
        registry.add("etx.security.enabled", () -> "false");
    }

    @Autowired
    private NotificationService notificationService;

    @Autowired
    private NotificationRepository notificationRepository;

    @Test
    void shouldTrackNotificationLifecycle() {
        var userId = UUID.randomUUID().toString();

        notificationService.sendNotification(
            userId,
            NotificationType.BOOKING_CONFIRMED,
            NotificationChannel.EMAIL,
            "Your Booking Confirmation",
            "Welcome to El Haouaria! Your booking is confirmed."
        );

        var notifications = notificationRepository.findByUserId(userId);
        assertThat(notifications).isNotEmpty();
        var sent = notifications.get(0);
        assertThat(sent.type()).isEqualTo(NotificationType.BOOKING_CONFIRMED);
        assertThat(sent.status()).isIn(NotificationStatus.SENT, NotificationStatus.PENDING);
    }
}
