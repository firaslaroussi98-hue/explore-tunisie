package tn.exploretunisia.production;

import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.ConfigurableEnvironment;

import java.util.Map;
import java.util.stream.Collectors;

/** With the profile `prod`, before anything connects to a database or opens a port. */
@AutoConfiguration
@Profile("prod")
public class ProductionCheckAutoConfiguration {

    @Bean
    static BeanFactoryPostProcessor productionCheck(ConfigurableEnvironment environment) {
        return beans -> {
            Map<String, String> problems = ProductionSettings.problems(environment);
            if (!problems.isEmpty()) {
                throw new IllegalStateException("Production refuses these settings:" + problems.entrySet().stream()
                        .map(problem -> "\n  " + problem.getKey() + " " + problem.getValue()).collect(Collectors.joining()));
            }
        };
    }
}
