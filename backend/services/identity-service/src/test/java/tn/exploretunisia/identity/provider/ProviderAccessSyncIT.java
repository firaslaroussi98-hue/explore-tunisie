package tn.exploretunisia.identity.provider;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import tn.exploretunisia.identity.provider.application.ProviderAccess;
import tn.exploretunisia.identity.provider.application.ProviderAccessSync;
import tn.exploretunisia.testsupport.TestInfrastructure;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

/** The role in Keycloak follows the decision, even when Keycloak is down or the decision changes meanwhile. */
@SpringBootTest
@ActiveProfiles("test")
@Tag("integration")
class ProviderAccessSyncIT {

    @DynamicPropertySource
    static void infrastructure(DynamicPropertyRegistry registry) {
        TestInfrastructure.postgres(registry);
        TestInfrastructure.kafka(registry);
    }

    @MockitoBean
    private ProviderAccess keycloak;
    @Autowired
    private ProviderAccessSync sync;
    @Autowired
    private JdbcClient jdbc;

    private final UUID user = UUID.randomUUID();
    private final UUID provider = UUID.randomUUID();

    @BeforeEach
    void approvedProvider() {
        jdbc.sql("UPDATE provider_profile SET access_pending = false").update();
        UUID profile = UUID.randomUUID();
        jdbc.sql("INSERT INTO user_profile (id, keycloak_user_id, email, created_at, updated_at, valid_from, version) "
                + "VALUES (?, ?, ?, now(), now(), now(), 0)").params(profile, user, user + "@example.test").update();
        jdbc.sql("INSERT INTO provider_profile (id, user_profile_id, business_name, contact_email, status, "
                + "access_pending, approved_at, created_at, updated_at, version) VALUES (?, ?, 'B', 'b@example.test', 'ACTIVE', "
                + "true, now(), now(), now(), 0)").params(provider, profile).update();
    }

    @Test
    void anApprovalIsAppliedOnce() {
        sync.run();
        verify(keycloak).grant(user, provider);
        assertThat(pending()).isFalse();

        clearInvocations(keycloak);
        sync.run();
        verifyNoInteractions(keycloak);
    }

    @Test
    void aSuspensionTakesTheAccessAway() {
        suspend();
        sync.run();
        verify(keycloak).revoke(user);
        assertThat(pending()).isFalse();
    }

    @Test
    void itIsTriedAgainWhenKeycloakIsDown() {
        doThrow(new IllegalStateException("down")).when(keycloak).grant(any(), any());
        sync.run();
        assertThat(pending()).isTrue();

        doNothing().when(keycloak).grant(any(), any());
        sync.run();
        assertThat(pending()).isFalse();
    }

    @Test
    void aSuspensionDuringTheCallIsNotLost() {
        doAnswer(call -> {
            suspend();
            // Another instance already applied the suspension before our "grant" arrived.
            jdbc.sql("UPDATE provider_profile SET access_pending = false WHERE id = ?").param(provider).update();
            return null;
        }).when(keycloak).grant(user, provider);

        sync.run();
        assertThat(pending()).as("our grant came last, so it must be corrected").isTrue();
        sync.run();
        verify(keycloak).revoke(user);
        assertThat(pending()).isFalse();
    }

    private void suspend() {
        jdbc.sql("UPDATE provider_profile SET status = 'SUSPENDED', access_pending = true, version = version + 1 "
                + "WHERE id = ?").param(provider).update();
    }

    private boolean pending() {
        return jdbc.sql("SELECT access_pending FROM provider_profile WHERE id = ?").param(provider)
                .query(Boolean.class).single();
    }
}
