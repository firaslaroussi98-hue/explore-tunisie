package tn.exploretunisia.identity.shared.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import tn.exploretunisia.commons.security.EndpointRules;

/** Access rules of this service. Anything not listed here is denied (see EndpointRules). */
@Configuration
public class SecurityConfig {

    @Bean
    EndpointRules endpointRules() {
        return requests -> requests
                // The address of anybody: for the account of notification-service only, not for staff.
                .requestMatchers(HttpMethod.GET, "/internal/contacts/*", "/internal/staff/*").hasRole("CONTACT_READER")
                .requestMatchers(HttpMethod.GET, "/api/v1/providers/*", "/api/v1/partners/*").permitAll()
                .requestMatchers("/api/v1/me", "/api/v1/me/closure", "/api/v1/users/register",
                        "/api/v1/me/provider-application", "/api/v1/me/provider-application/**",
                        "/api/v1/me/partner-application").authenticated()
                .requestMatchers("/api/v1/partner/profile").hasRole("PARTNER")
                .requestMatchers("/api/v1/provider/profile", "/api/v1/provider/stays-application",
                        "/api/v1/provider/stays-application/**").hasRole("PROVIDER")
                .requestMatchers("/api/v1/admin/provider-applications",
                        "/api/v1/admin/provider-applications/**", "/api/v1/admin/providers/*/suspend",
                        "/api/v1/admin/providers/*/reactivate", "/api/v1/admin/providers/*/stays/withdraw", "/api/v1/admin/provider-names",
                        "/api/v1/admin/providers/*/name/accept", "/api/v1/admin/providers/*/name/refuse",
                        "/api/v1/admin/partners", "/api/v1/admin/partners/*", "/api/v1/admin/partners/*/accept", "/api/v1/admin/partners/*/refuse",
                        "/api/v1/admin/partners/*/suspend", "/api/v1/admin/partners/*/reactivate").hasAnyRole("MODERATOR", "ADMIN")
                .requestMatchers(HttpMethod.POST, "/api/v1/admin/users/find", "/api/v1/admin/users/*/block",
                        "/api/v1/admin/users/*/unblock").hasRole("ADMIN")
                .requestMatchers(HttpMethod.GET, "/api/v1/admin/users/*").hasRole("ADMIN");
    }
}
