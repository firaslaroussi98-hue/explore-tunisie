package tn.exploretunisia.review.shared.config;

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
                .requestMatchers(HttpMethod.GET, "/api/v1/activities/*/reviews",
                        "/api/v1/activities/*/reviews/summary", "/api/v1/providers/*/reviews",
                        "/api/v1/providers/*/reviews/summary").permitAll()
                .requestMatchers("/api/v1/reviews", "/api/v1/reviews/*", "/api/v1/reviews/*/reports", "/api/v1/me/reviews",
                        "/api/v1/bookings/*/review").authenticated()
                .requestMatchers("/api/v1/provider/reviews", "/api/v1/provider/reviews/overview", "/api/v1/provider/reviews/months",
                        "/api/v1/provider/reviews/*/reply").hasRole("PROVIDER")
                .requestMatchers("/api/v1/admin/reviews/**").hasAnyRole("MODERATOR", "ADMIN");
    }
}
