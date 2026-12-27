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
import tn.exploretunisia.commons.audit.AuditLog;
import tn.exploretunisia.commons.audit.AuditRecorder;

import java.time.Instant;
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

    @Test
    default void theAuditLogIsFoundByPersonActionTargetAndTime() {
        Tools tools = auditTools();
        AuditLog log = new AuditLog(tools.jdbc());
        UUID moderator = UUID.randomUUID();
        List<String> targets = List.of(UUID.randomUUID().toString(), UUID.randomUUID().toString());
        signIn(moderator);
        try {
            targets.forEach(target -> new TransactionTemplate(tools.transactions()).executeWithoutResult(status ->
                    tools.audit().record("TEST_" + targets.indexOf(target), "Test", target, null)));
        } finally {
            SecurityContextHolder.clearContext();
        }
        Instant now = Instant.now();
        assertThat(log.find(new AuditLog.Filter(moderator, null, null, null, null), 0, 10).items())
                .extracting(AuditLog.Entry::targetId).containsExactly(targets.get(1), targets.get(0));
        assertThat(log.find(new AuditLog.Filter(moderator, null, null, null, null), 1, 1).items())
                .extracting(AuditLog.Entry::targetId).containsExactly(targets.get(0));
        assertThat(log.find(new AuditLog.Filter(moderator, "TEST_1", null, null, null), 0, 10).totalElements()).isOne();
        assertThat(log.find(new AuditLog.Filter(null, null, targets.get(0), now.minusSeconds(3600), now.plusSeconds(3600)), 0, 10)
                .items()).singleElement().satisfies(entry -> assertThat(entry.actorId()).isEqualTo(moderator));
        assertThat(log.find(new AuditLog.Filter(moderator, null, null, now.plusSeconds(3600), null), 0, 10).items()).isEmpty();
        assertThat(log.find(new AuditLog.Filter(moderator, null, null, null, now.minusSeconds(3600)), 0, 10).items()).isEmpty();
    }

    /** Two decisions of one transaction have the same time: neither may be lost between two pages. */
    @Test
    default void theAuditLogContinuesAfterTheLastEntryThatWasRead() {
        Tools tools = auditTools();
        AuditLog log = new AuditLog(tools.jdbc());
        UUID moderator = UUID.randomUUID();
        signIn(moderator);
        try {
            for (int i = 0; i < 2; i++) {
                new TransactionTemplate(tools.transactions()).executeWithoutResult(status -> {
                    for (int decision = 0; decision < 3; decision++) {
                        tools.audit().record("TEST_DECISION", "Test", UUID.randomUUID(), null);
                    }
                });
            }
        } finally {
            SecurityContextHolder.clearContext();
        }
        List<AuditLog.Entry> all = log.find(new AuditLog.Filter(moderator, null, null, null, null), 0, 10).items();
        assertThat(all).hasSize(6);
        List<AuditLog.Entry> read = new java.util.ArrayList<>();
        AuditLog.Position last = null;
        for (int i = 0; i < 6; i++) {
            AuditLog.Entry next = log.find(new AuditLog.Filter(moderator, null, null, null, null, last), 0, 1).items().getFirst();
            read.add(next);
            last = new AuditLog.Position(next.occurredAt(), next.id());
        }
        assertThat(read).isEqualTo(all);
        assertThat(log.find(new AuditLog.Filter(moderator, null, null, null, null, last), 0, 1).items()).isEmpty();
    }
}
