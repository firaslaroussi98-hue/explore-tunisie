package tn.exploretunisia.notification.shared.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tn.exploretunisia.commons.security.EndpointRules;

/** Access rules of this service. Anything not listed here is denied (see EndpointRules). */
@Configuration
public class SecurityConfig {

    @Bean
    EndpointRules endpointRules() {
        return requests -> requests
                .requestMatchers("/api/v1/notifications", "/api/v1/notifications/**").authenticated()
                .requestMatchers("/api/v1/admin/failed-emails", "/api/v1/admin/failed-emails/*/send-again").hasRole("ADMIN");
    }
}
