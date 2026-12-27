package tn.exploretunisia.commons.work;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.jdbc.autoconfigure.JdbcClientAutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tn.exploretunisia.commons.kafka.FailedEvents;
import tn.exploretunisia.commons.kafka.KafkaErrorHandlingAutoConfiguration;
import tn.exploretunisia.commons.outbox.OutboxAutoConfiguration;
import tn.exploretunisia.commons.outbox.OutboxRecorder;

@AutoConfiguration(after = {JdbcClientAutoConfiguration.class, OutboxAutoConfiguration.class, KafkaErrorHandlingAutoConfiguration.class})
@ConditionalOnBean(JdbcClient.class)
public class WaitingWorkAutoConfiguration {

    @Bean
    @ConditionalOnBean(FailedEvents.class)
    WaitingWork failedEventsWait() {
        return new WaitingWork("failed-events", "SELECT count(*) FROM failed_event WHERE status = 'OPEN'");
    }

    @Bean
    WaitingWorkCounter waitingWorkCounter(JdbcClient jdbc, ObjectProvider<WaitingWork> kinds,
                                          @Value("${spring.application.name}") String service) {
        return new WaitingWorkCounter(jdbc, kinds.orderedStream().toList(), service);
    }

    @Bean
    @ConditionalOnBean(OutboxRecorder.class)
    @ConditionalOnProperty(name = "etx.outbox.publisher.enabled", havingValue = "true", matchIfMissing = true)
    WaitingWorkReport waitingWorkReport(WaitingWorkCounter counter, OutboxRecorder outbox, PlatformTransactionManager transactions) {
        return new WaitingWorkReport(counter, outbox, new TransactionTemplate(transactions));
    }
}
