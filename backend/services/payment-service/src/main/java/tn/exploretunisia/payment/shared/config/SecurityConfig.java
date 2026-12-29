package tn.exploretunisia.payment.shared.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import tn.exploretunisia.commons.security.EndpointRules;

/**
 * Access rules of this service. Anything not listed here is denied (see EndpointRules).
 * The webhook is open because the provider adapter checks its signature.
 */
@Configuration
public class SecurityConfig {

    @Bean
    EndpointRules endpointRules() {
        return requests -> requests
                .requestMatchers(HttpMethod.POST, "/api/v1/webhooks/payments/*").permitAll()
                .requestMatchers("/api/v1/payments/**").authenticated()
                .requestMatchers(HttpMethod.GET, "/api/v1/euro-rate").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/v1/admin/euro-rates").hasAnyRole("FINANCE", "ADMIN")
                .requestMatchers(HttpMethod.POST, "/api/v1/admin/euro-rates").hasRole("FINANCE")
                // Not for administrators: they need no bank details.
                .requestMatchers("/api/v1/admin/earnings/*/payout-account/**", "/api/v1/admin/partner-earnings/*/payout-account/**").hasRole("FINANCE")
                .requestMatchers("/api/v1/admin/payments/**", "/api/v1/admin/refunds",
                        "/api/v1/admin/refunds/**", "/api/v1/admin/earnings", "/api/v1/admin/earnings/**",
                        "/api/v1/admin/partner-earnings", "/api/v1/admin/partner-earnings/**").hasAnyRole("FINANCE", "ADMIN")
                .requestMatchers("/api/v1/provider/earnings", "/api/v1/provider/earnings/entries",
                        "/api/v1/provider/earnings/months", "/api/v1/provider/earnings/statement", "/api/v1/provider/payout-account").hasRole("PROVIDER")
                .requestMatchers("/api/v1/partner/earnings", "/api/v1/partner/earnings/entries", "/api/v1/partner/earnings/months",
                        "/api/v1/partner/payout-account").hasRole("PARTNER")
                .requestMatchers(HttpMethod.GET, "/internal/customers/*/obligations", "/internal/providers/*/obligations",
                        "/internal/partners/*/obligations").hasRole("ACCOUNT_CHECKER");
    }
}
