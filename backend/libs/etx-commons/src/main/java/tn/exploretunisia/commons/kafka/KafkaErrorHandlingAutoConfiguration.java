package tn.exploretunisia.commons.kafka;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.jdbc.autoconfigure.JdbcClientAutoConfiguration;
import org.springframework.boot.kafka.autoconfigure.KafkaAutoConfiguration;
import org.springframework.boot.transaction.autoconfigure.TransactionAutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.kafka.config.KafkaListenerEndpointRegistry;
import org.springframework.kafka.listener.CommonErrorHandler;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.backoff.BackOff;
import org.springframework.util.backoff.FixedBackOff;
import tn.exploretunisia.commons.audit.AuditAutoConfiguration;
import tn.exploretunisia.commons.audit.AuditRecorder;
import tn.exploretunisia.commons.event.EventEnvelope;
import tn.exploretunisia.commons.outbox.OutboxAutoConfiguration;
import tn.exploretunisia.commons.outbox.OutboxRecorder;

/**
 * Retries a failed event a few times, then stores it in {@code failed_event} instead of
 * blocking the partition forever. The service needs that table and {@code audit_log}. While the database is unavailable no event could succeed, so it waits:
 * otherwise an outage of a few seconds would lose, for example, the suspension of a provider.
 */
@AutoConfiguration(after = {KafkaAutoConfiguration.class, JdbcClientAutoConfiguration.class,
        TransactionAutoConfiguration.class, AuditAutoConfiguration.class, OutboxAutoConfiguration.class})
@ConditionalOnBean({KafkaListenerEndpointRegistry.class, AuditRecorder.class})
@Import(FailedEventController.class)
public class KafkaErrorHandlingAutoConfiguration {

    @Bean
    FailedEvents failedEvents(JdbcClient jdbc, PlatformTransactionManager transactions, AuditRecorder audit,
                              KafkaListenerEndpointRegistry registry, FailedEventAlert alert) {
        return new FailedEvents(jdbc, new TransactionTemplate(transactions), audit, new LocalListeners(registry), alert);
    }

    /** notification-service, which publishes nothing and tells the team itself, has its own. */
    @Bean
    @ConditionalOnMissingBean
    FailedEventAlert failedEventAlert(OutboxRecorder outbox, @Value("${spring.application.name}") String service) {
        return (failedEvent, topic) -> outbox.record(FailedEventAlert.TOPIC, "FailedEvent", failedEvent.toString(),
                EventEnvelope.of(FailedEventAlert.EVENT_GIVEN_UP, 1, failedEvent.toString(), 1L, null, new FailedEventAlert.Payload(service, topic)));
    }

    @Bean
    @ConditionalOnMissingBean(CommonErrorHandler.class)
    DefaultErrorHandler kafkaErrorHandler(FailedEvents failedEvents) {
        DefaultErrorHandler handler = new DefaultErrorHandler(failedEvents::store, new FixedBackOff(1_000L, 3L));
        BackOff untilTheDatabaseIsBack = new FixedBackOff(1_000L, FixedBackOff.UNLIMITED_ATTEMPTS);
        handler.setBackOffFunction((event, failure) -> databaseUnavailable(failure) ? untilTheDatabaseIsBack : null);
        return handler;
    }

    private static boolean databaseUnavailable(Throwable failure) {
        for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
            if (cause instanceof DataAccessResourceFailureException || cause instanceof CannotCreateTransactionException) {
                return true;
            }
        }
        return false;
    }
}
