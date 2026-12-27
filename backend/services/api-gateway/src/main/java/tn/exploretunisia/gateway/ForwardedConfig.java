package tn.exploretunisia.gateway;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.server.adapter.ForwardedHeaderTransformer;

/**
 * The proxy replaces {@code X-Forwarded-*}, but may hand on a {@code Forwarded} header that the visitor invented. Spring
 * would prefer that one, and everybody could choose a new address for each request.
 */
@Configuration
class ForwardedConfig {

    @Bean
    @ConditionalOnProperty(name = "server.forward-headers-strategy", havingValue = "framework")
    ForwardedHeaderTransformer forwardedHeaderTransformer() {
        return new ForwardedHeaderTransformer(false);
    }
}
