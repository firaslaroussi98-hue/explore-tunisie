package tn.exploretunisia.commons.history;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.jackson.autoconfigure.JacksonAutoConfiguration;
import org.springframework.boot.jdbc.autoconfigure.JdbcClientAutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import tools.jackson.databind.json.JsonMapper;

/** A service that turns it on needs the {@code record_history} table and its triggers in its migrations. */
@AutoConfiguration(after = {JdbcClientAutoConfiguration.class, JacksonAutoConfiguration.class})
@ConditionalOnBean(JdbcClient.class)
@ConditionalOnProperty("etx.history.enabled")
@Import(HistoryController.class)
public class HistoryAutoConfiguration {

    @Bean
    HistoryLog historyLog(JdbcClient jdbc, JsonMapper json) {
        return new HistoryLog(jdbc, json);
    }

    @Bean
    ActorOfTransaction actorOfTransaction(JdbcClient jdbc) {
        return new ActorOfTransaction(jdbc);
    }
}
