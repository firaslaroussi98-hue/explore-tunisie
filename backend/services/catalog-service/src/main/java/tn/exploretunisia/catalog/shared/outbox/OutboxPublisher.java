package tn.exploretunisia.catalog.shared.outbox;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.domain.Limit;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Reliability pattern: publish rows written by the transactional outbox.
 *
 * <p>No database transaction is held while the network call to Kafka is in flight:
 * the batch is read first, published, then each row is marked in its own short
 * transaction. Publishing stops at the first failure to preserve per-aggregate
 * ordering; the remaining rows are retried on the next poll.</p>
 */
@Component
@ConditionalOnProperty(name = "etx.outbox.publisher.enabled", havingValue = "true", matchIfMissing = true)
public class OutboxPublisher {

    private static final Logger log = LoggerFactory.getLogger(OutboxPublisher.class);
    private static final int BATCH_SIZE = 100;

    private final OutboxEventRepository repository;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final Duration sendTimeout = Duration.ofSeconds(5);

    public OutboxPublisher(OutboxEventRepository repository, KafkaTemplate<String, String> kafkaTemplate) {
        this.repository = repository;
        this.kafkaTemplate = kafkaTemplate;
    }

    @Scheduled(fixedDelayString = "${etx.outbox.poll-interval-ms:5000}", initialDelayString = "${etx.outbox.initial-delay-ms:5000}")
    public void publishPending() {
        List<OutboxEvent> batch = repository.findByPublishedAtIsNullOrderByOccurredAtAsc(Limit.of(BATCH_SIZE));
        for (OutboxEvent event : batch) {
            try {
                kafkaTemplate.send(event.getEventType(), event.getAggregateId(), event.getPayload())
                        .get(sendTimeout.toMillis(), java.util.concurrent.TimeUnit.MILLISECONDS);
                markPublished(event.getId());
            } catch (InterruptedException ie) {
                Thread.currentThread().interrupt();
                return;
            } catch (Exception ex) {
                markFailed(event.getId(), ex.getMessage());
                log.warn("Outbox publish failed for event {} ({}); will retry", event.getId(), event.getEventType());
                return; // preserve ordering
            }
        }
    }

    private void markPublished(UUID id) {
        repository.findById(id).ifPresent(e -> {
            e.markPublished(Instant.now());
            repository.save(e);
        });
    }

    private void markFailed(UUID id, String error) {
        repository.findById(id).ifPresent(e -> {
            e.markFailed(error);
            repository.save(e);
        });
    }
}
