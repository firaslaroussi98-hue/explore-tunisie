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
        for (String[] call : new String[][]{{"GET", ""}, {"GET", "/x"}, {"POST", "/x/publish"}, {"POST", "/x/reject"},
                {"POST", "/x/suspend"}, {"POST", "/x/reinstate"}}) {
            String path = "/api/v1/admin/activities" + call[1];
            assertThat(List.of("MODERATOR", "ADMIN")).allMatch(role -> allowed(role, call[0], path));
            assertThat(List.of("SUPPORT", "FINANCE", "PROVIDER", "TRAVELER"))
                    .noneMatch(role -> allowed(role, call[0], path));
        }
    }

    @Test
    void onlyProvidersWriteActivities() {
        assertThat(allowed("PROVIDER", "PUT", "/api/v1/provider/activities/x")).isTrue();
        assertThat(List.of("MODERATOR", "ADMIN", "TRAVELER"))
                .noneMatch(role -> allowed(role, "PUT", "/api/v1/provider/activities/x"));
    }
}
