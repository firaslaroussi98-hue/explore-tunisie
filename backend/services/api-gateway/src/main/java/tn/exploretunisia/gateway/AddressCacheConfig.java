package tn.exploretunisia.gateway;

import org.springframework.cloud.gateway.config.HttpClientCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;

/**
 * A replaced container gets a new address, while Docker lets clients keep the old one for ten minutes.
 * The gateway asks again after a few seconds, or a release would answer 503 for that long.
 */
@Configuration
class AddressCacheConfig {

    @Bean
    HttpClientCustomizer shortAddressCache() {
        return http -> http.resolver(names -> names.cacheMaxTimeToLive(Duration.ofSeconds(5)));
    }
}
