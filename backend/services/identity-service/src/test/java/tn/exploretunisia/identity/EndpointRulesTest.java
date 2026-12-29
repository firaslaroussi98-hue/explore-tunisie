package tn.exploretunisia.identity;

import org.junit.jupiter.api.Test;
import tn.exploretunisia.identity.shared.config.SecurityConfig;
import tn.exploretunisia.testsupport.EndpointRulesContract;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class EndpointRulesTest extends EndpointRulesContract {

    EndpointRulesTest() {
        super(SecurityConfig.class, "tn.exploretunisia.identity");
    }

    /** Not even an administrator, and not the general service account. */
    @Test
    void onlyNotificationServiceReadsAddresses() {
        assertThat(allowed("CONTACT_READER", "GET", "/internal/contacts/x")).isTrue();
        assertThat(allowed("CONTACT_READER", "GET", "/internal/staff/ADMIN")).isTrue();
        assertThat(allowed("ADMIN", "GET", "/internal/staff/ADMIN")).isFalse();
        assertThat(allowed("CONTACT_READER", "POST", "/internal/contacts/x")).isFalse();
        assertThat(List.of("ADMIN", "MODERATOR", "SUPPORT", "FINANCE", "PROVIDER", "TRAVELER", "SERVICE"))
                .noneMatch(role -> allowed(role, "GET", "/internal/contacts/x"));
    }

    @Test
    void onlyTheResponsibleStaffDecides() {
        assertThat(allowed("MODERATOR", "POST", "/api/v1/admin/provider-applications/x/approve")).isTrue();
        assertThat(allowed("ADMIN", "POST", "/api/v1/admin/provider-applications/x/approve")).isTrue();
        assertThat(List.of("SUPPORT", "FINANCE", "PROVIDER", "TRAVELER"))
                .noneMatch(role -> allowed(role, "POST", "/api/v1/admin/provider-applications/x/approve"));
    }

    @Test
    void aLicenceIsSentByAProviderAndWithdrawnByStaff() {
        assertThat(allowed("PROVIDER", "POST", "/api/v1/provider/stays-application/submit")).isTrue();
        assertThat(allowed("TRAVELER", "PUT", "/api/v1/provider/stays-application")).isFalse();
        assertThat(allowed("MODERATOR", "POST", "/api/v1/admin/providers/x/stays/withdraw")).isTrue();
        assertThat(List.of("SUPPORT", "FINANCE", "PROVIDER", "TRAVELER"))
                .noneMatch(role -> allowed(role, "POST", "/api/v1/admin/providers/x/stays/withdraw"));
    }

    @Test
    void theTeamDecidesAboutPartnersAndPartnersOnlyAboutTheirDetails() {
        for (String decision : List.of("accept", "refuse", "suspend", "reactivate")) {
            assertThat(allowed("MODERATOR", "POST", "/api/v1/admin/partners/x/" + decision)).isTrue();
            assertThat(allowed("ADMIN", "POST", "/api/v1/admin/partners/x/" + decision)).isTrue();
            assertThat(List.of("SUPPORT", "FINANCE", "PROVIDER", "PARTNER", "TRAVELER"))
                    .noneMatch(role -> allowed(role, "POST", "/api/v1/admin/partners/x/" + decision));
        }
        assertThat(allowed("PARTNER", "PATCH", "/api/v1/partner/profile")).isTrue();
        assertThat(List.of("ADMIN", "PROVIDER", "TRAVELER")).noneMatch(role -> allowed(role, "PATCH", "/api/v1/partner/profile"));
        assertThat(List.of("/api/v1/provider/profile", "/api/v1/admin/partners")).noneMatch(path -> allowed("PARTNER", "GET", path));
    }
}
