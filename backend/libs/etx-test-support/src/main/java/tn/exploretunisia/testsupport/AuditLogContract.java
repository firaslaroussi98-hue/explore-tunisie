package tn.exploretunisia.testsupport;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tn.exploretunisia.commons.audit.AuditRecorder;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** For the database test of every service in which staff decide something. */
public interface AuditLogContract {

    record Tools(AuditRecorder audit, JdbcClient jdbc, PlatformTransactionManager transactions) {
    }

    Tools auditTools();

    static void signIn(UUID user) {
        Jwt jwt = Jwt.withTokenValue("t").header("alg", "none").subject(user.toString()).build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt));
    }

    @Test
    default void theAuditLogKeepsWhoDecidedAndCannotBeChanged() {
        Tools tools = auditTools();
        UUID moderator = UUID.randomUUID();
        String target = UUID.randomUUID().toString();
        signIn(moderator);
        try {
            new TransactionTemplate(tools.transactions()).executeWithoutResult(status ->
                    tools.audit().record("TEST_DECISION", "Test", target, "because"));
            assertThatThrownBy(() -> tools.audit().record("TEST_DECISION", "Test", target, null))
                    .as("without a transaction the decision and its trace could diverge")
                    .isInstanceOf(IllegalTransactionStateException.class);
        } finally {
            SecurityContextHolder.clearContext();
        }

        assertThat(tools.jdbc().sql("SELECT actor_id FROM audit_log WHERE target_id = ?").param(target)
                .query(UUID.class).list()).containsExactly(moderator);
        for (String change : List.of("UPDATE audit_log SET action = 'X'", "DELETE FROM audit_log",
                "TRUNCATE audit_log")) {
            assertThatThrownBy(() -> tools.jdbc().sql(change).update()).as(change)
                    .isInstanceOf(DataAccessException.class).hasMessageContaining("append-only");
        }
    }
}
