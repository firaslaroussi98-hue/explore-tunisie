package tn.exploretunisia.commons.outbox;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.jackson.autoconfigure.JacksonAutoConfiguration;
import org.springframework.boot.jdbc.autoconfigure.JdbcClientAutoConfiguration;
import org.springframework.boot.kafka.autoconfigure.KafkaAutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.EnableScheduling;
import tn.exploretunisia.commons.event.ProcessedEvents;
import tools.jackson.databind.json.JsonMapper;

import javax.sql.DataSource;

/** Services without events (notification) switch this off with {@code etx.outbox.enabled=false}. */
@AutoConfiguration(after = {JdbcClientAutoConfiguration.class, JacksonAutoConfiguration.class,
        KafkaAutoConfiguration.class})
@ConditionalOnBean(JdbcClient.class)
@ConditionalOnProperty(name = "etx.outbox.enabled", havingValue = "true", matchIfMissing = true)
public class OutboxAutoConfiguration {

    @Bean
    OutboxRecorder outboxRecorder(JdbcClient jdbc, JsonMapper json) {
        return new OutboxRecorder(jdbc, json);
    }

    @Bean
    ProcessedEvents processedEvents(JdbcClient jdbc) {
        return new ProcessedEvents(jdbc);
    }

    @Configuration(proxyBeanMethods = false)
    @EnableScheduling
    @ConditionalOnProperty(name = "etx.outbox.publisher.enabled", havingValue = "true", matchIfMissing = true)
    static class PublisherConfiguration {

        @Bean
        OutboxPublisher outboxPublisher(DataSource dataSource, KafkaTemplate<String, String> kafka) {
            return new OutboxPublisher(dataSource, kafka);
        }
    }
}
