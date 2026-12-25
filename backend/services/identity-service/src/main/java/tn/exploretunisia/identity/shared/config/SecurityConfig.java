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
                .requestMatchers(HttpMethod.GET, "/api/v1/providers/*").permitAll()
                .requestMatchers("/api/v1/me", "/api/v1/users/register").authenticated()
                .requestMatchers("/api/v1/provider/profile", "/api/v1/provider/verifications").hasRole("PROVIDER")
                .requestMatchers("/api/v1/admin/provider-verifications",
                        "/api/v1/admin/provider-verifications/**").hasAnyRole("MODERATOR", "ADMIN");
    }
}
