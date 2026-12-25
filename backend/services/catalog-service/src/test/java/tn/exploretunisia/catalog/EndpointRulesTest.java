package tn.exploretunisia.catalog;

import org.junit.jupiter.api.Test;
import tn.exploretunisia.catalog.shared.config.SecurityConfig;
import tn.exploretunisia.testsupport.EndpointRulesContract;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class EndpointRulesTest extends EndpointRulesContract {

    EndpointRulesTest() {
        super(SecurityConfig.class, "tn.exploretunisia.catalog");
    }

    @Test
    void onlyTheResponsibleStaffDecides() {
        assertThat(allowed("MODERATOR", "POST", "/api/v1/admin/activities/x/publish")).isTrue();
        assertThat(allowed("ADMIN", "POST", "/api/v1/admin/activities/x/publish")).isTrue();
        assertThat(List.of("SUPPORT", "FINANCE", "PROVIDER", "TRAVELER"))
                .noneMatch(role -> allowed(role, "POST", "/api/v1/admin/activities/x/publish"));
    }
}
