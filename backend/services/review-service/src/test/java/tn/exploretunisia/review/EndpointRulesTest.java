package tn.exploretunisia.review;

import org.junit.jupiter.api.Test;
import tn.exploretunisia.review.shared.config.SecurityConfig;
import tn.exploretunisia.testsupport.EndpointRulesContract;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class EndpointRulesTest extends EndpointRulesContract {

    EndpointRulesTest() {
        super(SecurityConfig.class, "tn.exploretunisia.review");
    }

    @Test
    void onlyTheResponsibleStaffDecides() {
        assertThat(allowed("MODERATOR", "POST", "/api/v1/admin/reviews/x/moderation")).isTrue();
        assertThat(allowed("ADMIN", "POST", "/api/v1/admin/reviews/x/moderation")).isTrue();
        assertThat(List.of("SUPPORT", "FINANCE", "PROVIDER", "TRAVELER"))
                .noneMatch(role -> allowed(role, "POST", "/api/v1/admin/reviews/x/moderation"));
    }

    @Test
    void onlyProvidersAnswer() {
        assertThat(allowed("PROVIDER", "GET", "/api/v1/provider/reviews")).isTrue();
        assertThat(allowed("PROVIDER", "POST", "/api/v1/provider/reviews/x/reply")).isTrue();
        assertThat(List.of("MODERATOR", "ADMIN", "TRAVELER"))
                .noneMatch(role -> allowed(role, "POST", "/api/v1/provider/reviews/x/reply"));
    }
}
