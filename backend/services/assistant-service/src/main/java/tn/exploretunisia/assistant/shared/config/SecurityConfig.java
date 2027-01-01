package tn.exploretunisia.assistant.shared.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import tn.exploretunisia.assistant.application.AssistantProperties;
import tn.exploretunisia.commons.security.EndpointRules;

/** Access rules of this service. Anything not listed here is denied (see EndpointRules). */
@Configuration
@EnableConfigurationProperties(AssistantProperties.class)
public class SecurityConfig {

    /** Without an account (owner). The gateway limits each visitor. */
    @Bean
    EndpointRules endpointRules() {
        return requests -> requests.requestMatchers(HttpMethod.POST, "/api/v1/assistant/messages").permitAll();
    }
}
