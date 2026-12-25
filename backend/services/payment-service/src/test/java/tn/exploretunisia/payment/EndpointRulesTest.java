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
        assertThat(allowed("FINANCE", "POST", "/api/v1/admin/refunds/x/process")).isTrue();
        assertThat(allowed("ADMIN", "POST", "/api/v1/admin/refunds/x/process")).isTrue();
        assertThat(List.of("SUPPORT", "MODERATOR", "PROVIDER", "TRAVELER"))
                .noneMatch(role -> allowed(role, "POST", "/api/v1/admin/refunds/x/process"));
    }
}
