package tn.exploretunisia.commons.audit;

import org.slf4j.MDC;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tn.exploretunisia.commons.security.CurrentPrincipal;
import tn.exploretunisia.commons.web.CorrelationIdFilter;

import java.util.UUID;

/**
 * Writes what a staff member did to the service's append-only {@code audit_log}, in the transaction of
 * the decision itself: neither exists without the other. The person comes from the token, never from
 * the caller. Do not put personal data in {@code detail}.
 */
public class AuditRecorder {

    private final JdbcClient jdbc;
    private final CurrentPrincipal currentPrincipal;

    public AuditRecorder(JdbcClient jdbc, CurrentPrincipal currentPrincipal) {
        this.jdbc = jdbc;
        this.currentPrincipal = currentPrincipal;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void record(String action, String targetType, Object targetId, String detail) {
        jdbc.sql("""
                        INSERT INTO audit_log (id, actor_id, action, target_type, target_id, detail, correlation_id)
                        VALUES (?, ?, ?, ?, ?, ?, ?)
                        """)
                .params(UUID.randomUUID(), currentPrincipal.userId(), action, targetType, targetId.toString(),
                        detail, MDC.get(CorrelationIdFilter.MDC_KEY))
                .update();
    }
}
