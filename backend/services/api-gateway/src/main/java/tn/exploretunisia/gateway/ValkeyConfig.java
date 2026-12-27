package tn.exploretunisia.gateway;

import io.lettuce.core.ClientOptions.DisconnectedBehavior;
import org.springframework.boot.data.redis.autoconfigure.LettuceClientOptionsBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Without Valkey every request would wait for the timeout, several times in one page. The public pages work without it. */
@Configuration
class ValkeyConfig {

    @Bean
    LettuceClientOptionsBuilderCustomizer failAtOnceWithoutValkey() {
        return options -> options.disconnectedBehavior(DisconnectedBehavior.REJECT_COMMANDS);
    }
}
