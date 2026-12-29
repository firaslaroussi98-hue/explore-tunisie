package tn.exploretunisia.booking.shared.config;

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
                .requestMatchers(HttpMethod.GET, "/api/v1/activities/*/schedules", "/api/v1/activities/*/schedules/*",
                        "/api/v1/cancellation-policies").permitAll()
                .requestMatchers("/api/v1/bookings", "/api/v1/bookings/**", "/api/v1/me/bookings").authenticated()
                .requestMatchers("/api/v1/provider/activities/*/schedules", "/api/v1/provider/schedules",
                        "/api/v1/provider/schedules/**", "/api/v1/provider/bookings",
                        "/api/v1/provider/bookings/**").hasRole("PROVIDER")
                .requestMatchers("/api/v1/admin/bookings/**", "/api/v1/admin/schedules/**").hasAnyRole("SUPPORT", "ADMIN")
                .requestMatchers(HttpMethod.GET, "/internal/customers/*/obligations", "/internal/providers/*/obligations",
                        "/internal/partners/*/obligations").hasRole("ACCOUNT_CHECKER")
                .requestMatchers(HttpMethod.POST, "/internal/customers/*/closing", "/internal/providers/*/closing",
                        "/internal/partners/*/closing").hasRole("ACCOUNT_CHECKER");
    }
}
