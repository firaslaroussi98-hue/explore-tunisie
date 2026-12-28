package tn.exploretunisia.catalog.shared.config;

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
                .requestMatchers(HttpMethod.GET, "/api/v1/activities", "/api/v1/activities/*",
                        "/api/v1/categories", "/api/v1/destinations", "/api/v1/destinations/*",
                        "/api/v1/regions", "/api/v1/regions/*").permitAll()
                .requestMatchers("/api/v1/provider/activities", "/api/v1/provider/activities/**").hasRole("PROVIDER")
                .requestMatchers("/api/v1/admin/activities", "/api/v1/admin/activities/**").hasAnyRole("MODERATOR", "ADMIN")
                .requestMatchers("/api/v1/admin/categories", "/api/v1/admin/categories/*", "/api/v1/admin/regions",
                        "/api/v1/admin/regions/*", "/api/v1/admin/destinations",
                        "/api/v1/admin/destinations/*", "/api/v1/admin/destinations/*/photos",
                        "/api/v1/admin/destinations/*/photos/*", "/api/v1/admin/destinations/*/photos/*/complete").hasRole("ADMIN");
    }
}
