package tn.exploretunisia.identity.shared.outbox;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.domain.Limit;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Publishes transactional-outbox rows without holding a database transaction during the
 * Kafka network call. Stops at the first failure to preserve per-aggregate ordering.
 */
@Component
@ConditionalOnProperty(name = "etx.outbox.publisher.enabled", havingValue = "true", matchIfMissing = true)
public class OutboxPublisher {

    private static final Logger log = LoggerFactory.getLogger(OutboxPublisher.class);
    private static final int BATCH_SIZE = 100;
    private static final Duration SEND_TIMEOUT = Duration.ofSeconds(5);

    private final OutboxEventRepository repository;
    private final KafkaTemplate<String, String> kafkaTemplate;

    public OutboxPublisher(OutboxEventRepository repository, KafkaTemplate<String, String> kafkaTemplate) {
        this.repository = repository;
        this.kafkaTemplate = kafkaTemplate;
    }

    @Scheduled(fixedDelayString = "${etx.outbox.poll-interval-ms:5000}",
            initialDelayString = "${etx.outbox.initial-delay-ms:5000}")
    public void publishPending() {
        List<OutboxEvent> batch = repository.findByPublishedAtIsNullOrderByOccurredAtAsc(Limit.of(BATCH_SIZE));
        for (OutboxEvent event : batch) {
            try {
                kafkaTemplate.send(event.getEventType(), event.getAggregateId(), event.getPayload())
                        .get(SEND_TIMEOUT.toMillis(), TimeUnit.MILLISECONDS);
                markPublished(event.getId());
            } catch (InterruptedException ie) {
                Thread.currentThread().interrupt();
                return;
            } catch (Exception ex) {
                markFailed(event.getId(), ex.getMessage());
                log.warn("Outbox publish failed for event {} ({}); will retry",
                        event.getId(), event.getEventType());
                return;
            }
        }
    }

    @Transactional
    void markPublished(java.util.UUID id) {
        repository.findById(id).ifPresent(e -> {
            e.markPublished(Instant.now());
            repository.save(e);
        });
    }

    @Transactional
    void markFailed(java.util.UUID id, String error) {
        repository.findById(id).ifPresent(e -> {
            e.markFailed(error);
            repository.save(e);
        });
    }
}
