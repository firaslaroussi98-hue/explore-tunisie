package tn.exploretunisia.review;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import tn.exploretunisia.commons.audit.AuditRecorder;
import tn.exploretunisia.commons.outbox.OutboxPublisher;
import tn.exploretunisia.review.review.application.ReviewService;
import tn.exploretunisia.review.review.domain.ReviewDomainException;
import tn.exploretunisia.review.review.domain.ReviewModerationStatus;
import tn.exploretunisia.testsupport.AuditLogContract;
import tn.exploretunisia.testsupport.TestInfrastructure;

import javax.sql.DataSource;
import java.time.Duration;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

/** The review workflow against real PostgreSQL and Kafka. */
@SpringBootTest
@ActiveProfiles("test")
@Tag("integration")
class ReviewServiceIT implements AuditLogContract {

    @DynamicPropertySource
    static void infrastructure(DynamicPropertyRegistry registry) {
        TestInfrastructure.postgres(registry);
        TestInfrastructure.kafka(registry);
    }

    @Autowired
    private ReviewService reviews;
    @Autowired
    private KafkaTemplate<String, String> kafka;
    @Autowired
    private JdbcClient jdbc;
    @Autowired
    private DataSource dataSource;

    @Test
    void onlyACompletedBookingOfTheSameTravelerCanBeReviewedOnce() {
        UUID booking = UUID.randomUUID();
        UUID activity = UUID.randomUUID();
        UUID traveler = UUID.randomUUID();
        assertThatThrownBy(() -> reviews.createReview(booking, traveler, 5, "Too early"))
                .isInstanceOf(ReviewDomainException.class);

        String completed = """
                {"eventId":"%s","eventType":"booking.completed.v1","schemaVersion":1,
                 "occurredAt":"2026-11-07T14:00:00Z","aggregateId":"%s",
                 "payload":{"bookingId":"%s","activityId":"%s","customerId":"%s","status":"COMPLETED"}}
                """.formatted(UUID.randomUUID(), booking, booking, activity, traveler);
        kafka.send("booking.completed.v1", completed);
        kafka.send("booking.completed.v1", completed); // redelivery must be harmless
        await().atMost(Duration.ofSeconds(30)).until(() -> jdbc.sql(
                "SELECT count(*) FROM completed_booking WHERE booking_id = ?").param(booking).query(Long.class)
                .single() == 1);

        assertThatThrownBy(() -> reviews.createReview(booking, UUID.randomUUID(), 5, "Not mine"))
                .isInstanceOf(ReviewDomainException.class);
        var created = reviews.createReview(booking, traveler, 5, "Outstanding");
        assertThatThrownBy(() -> reviews.createReview(booking, traveler, 1, "Again"))
                .isInstanceOf(ReviewDomainException.class);

        assertThat(reviews.getReviewsForActivity(activity, PageRequest.of(0, 20)).items()).isEmpty();
        AuditLogContract.signIn(UUID.randomUUID()); // the audit log needs to know who decides
        reviews.moderateReview(created.id(), ReviewModerationStatus.APPROVED, UUID.randomUUID(), "ok");
        assertThat(reviews.getReviewsForActivity(activity, PageRequest.of(0, 20)).items()).hasSize(1);

        // Submitted and approved events are stored with the change, then reach Kafka in order.
        new OutboxPublisher(dataSource, kafka).publishPending();
        assertThat(jdbc.sql("SELECT event_type FROM outbox_event WHERE published_at IS NOT NULL ORDER BY sequence")
                .query(String.class).list()).containsExactly("review.submitted.v1", "review.approved.v1");
    }

    @Autowired
    private AuditRecorder audit;
    @Autowired
    private PlatformTransactionManager transactions;

    @Override
    public Tools auditTools() {
        return new Tools(audit, jdbc, transactions);
    }
}
