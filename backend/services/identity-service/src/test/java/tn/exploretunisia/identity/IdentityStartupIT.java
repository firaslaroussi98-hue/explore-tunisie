package tn.exploretunisia.identity;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import tn.exploretunisia.commons.audit.AuditRecorder;
import tn.exploretunisia.commons.history.HistoryLog;
import tn.exploretunisia.identity.user.application.UserService;
import tn.exploretunisia.testsupport.AuditLogContract;
import tn.exploretunisia.testsupport.HistoryContract;
import tn.exploretunisia.testsupport.TestInfrastructure;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;

import static org.assertj.core.api.Assertions.assertThat;

/** Starts the whole service on real PostgreSQL and Kafka: migrations run and match the entities. */
@SpringBootTest
@ActiveProfiles("test")
@Tag("integration")
class IdentityStartupIT implements AuditLogContract, HistoryContract {

    @DynamicPropertySource
    static void infrastructure(DynamicPropertyRegistry registry) {
        TestInfrastructure.postgres(registry);
        TestInfrastructure.kafka(registry);
    }

    @Autowired
    private HistoryLog historyLog;
    @Autowired
    private JdbcClient jdbc;

    @Test
    void migrationsRunAndMatchTheEntities() {
        assertThat(jdbc.sql("SELECT count(*) FROM flyway_schema_history WHERE success").query(Long.class).single())
                .isPositive();
    }

    @Autowired
    private UserService users;

    /** Two tabs open the site at the same time after the first login. */
    @Test
    void simultaneousRegistrationsReturnTheSameProfile() throws Exception {
        for (int round = 0; round < 10; round++) {
            UUID user = UUID.randomUUID();
            CyclicBarrier together = new CyclicBarrier(2);
            Callable<UUID> register = () -> {
                Jwt jwt = Jwt.withTokenValue("t").header("alg", "none").subject(user.toString())
                        .claim("email", user + "@example.test").claim("email_verified", true).build();
                SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt));
                together.await();
                return users.registerCurrentUser("A", "B", "FR").getId();
            };
            try (var threads = Executors.newFixedThreadPool(2)) {
                var first = threads.submit(register);
                var second = threads.submit(register);
                assertThat(first.get()).isEqualTo(second.get());
            }
        }
    }

    @Autowired
    private AuditRecorder audit;
    @Autowired
    private PlatformTransactionManager transactions;

    @Override
    public HistoryTools historyTools() {
        return new HistoryTools(historyLog, jdbc, transactions, Set.of());
    }

    @Override
    public Tools auditTools() {
        return new Tools(audit, jdbc, transactions);
    }
}
