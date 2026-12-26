package tn.exploretunisia.payment;

import org.junit.jupiter.api.Test;
import tn.exploretunisia.payment.shared.config.SecurityConfig;
import tn.exploretunisia.testsupport.EndpointRulesContract;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class EndpointRulesTest extends EndpointRulesContract {

    EndpointRulesTest() {
        super(SecurityConfig.class, "tn.exploretunisia.payment");
    }

    @Test
    void onlyTheResponsibleStaffDecides() {
        for (String path : List.of("/api/v1/admin/refunds/x/send-again", "/api/v1/admin/refunds/x/complete",
                "/api/v1/admin/payments/to-check/x/close")) {
            assertThat(allowed("FINANCE", "POST", path)).isTrue();
            assertThat(allowed("ADMIN", "POST", path)).isTrue();
            assertThat(List.of("SUPPORT", "MODERATOR", "PROVIDER", "TRAVELER")).noneMatch(role -> allowed(role, "POST", path));
        }
    }
}
