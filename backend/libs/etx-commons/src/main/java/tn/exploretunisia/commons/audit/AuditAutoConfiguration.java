package tn.exploretunisia.commons.audit;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.jdbc.autoconfigure.JdbcClientAutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import tn.exploretunisia.commons.security.CurrentPrincipal;
import tn.exploretunisia.commons.security.ServiceSecurityAutoConfiguration;

/** A service that uses the recorder also needs the {@code audit_log} table in its migrations. */
@AutoConfiguration(after = {JdbcClientAutoConfiguration.class, ServiceSecurityAutoConfiguration.class})
@ConditionalOnBean({JdbcClient.class, CurrentPrincipal.class})
@Import(AuditLogController.class)
public class AuditAutoConfiguration {

    @Bean
    AuditRecorder auditRecorder(JdbcClient jdbc, CurrentPrincipal currentPrincipal) {
        return new AuditRecorder(jdbc, currentPrincipal);
    }

    @Bean
    AuditLog auditLog(JdbcClient jdbc) {
        return new AuditLog(jdbc);
    }
}
