package tn.exploretunisia.commons.security;

import java.util.Set;
import java.util.stream.Collectors;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.source.JWKSetBasedJWKSource;
import com.nimbusds.jose.proc.JWSVerificationKeySelector;
import com.nimbusds.jose.proc.SecurityContext;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.security.autoconfigure.actuate.web.servlet.ManagementWebSecurityAutoConfiguration;
import org.springframework.boot.security.oauth2.server.resource.autoconfigure.JwkSetUriJwtDecoderBuilderCustomizer;
import org.springframework.boot.security.oauth2.server.resource.autoconfigure.OAuth2ResourceServerAutoConfiguration;
import org.springframework.boot.security.oauth2.server.resource.autoconfigure.OAuth2ResourceServerProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Stateless bearer-token security shared by the services. Each service validates the token
 * itself; the gateway is not a security boundary. There is no CORS configuration because
 * browsers only ever talk to the gateway, and no CSRF protection because services never
 * read cookies.
 */
@AutoConfiguration(before = {OAuth2ResourceServerAutoConfiguration.class, ManagementWebSecurityAutoConfiguration.class})
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@EnableConfigurationProperties(OAuth2ResourceServerProperties.class)
@EnableWebSecurity
@EnableMethodSecurity
public class ServiceSecurityAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    SecurityFilterChain serviceFilterChain(HttpSecurity http, EndpointRules rules) {
        return http
                .csrf(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(requests -> {
                    requests.requestMatchers(HttpMethod.GET, "/actuator/health", "/actuator/health/**",
                            "/actuator/info", "/v3/api-docs", "/v3/api-docs/**", "/swagger-ui/**",
                            "/swagger-ui.html").permitAll();
                    // The pages that every service has for the administrators, see AuditLogController and FailedEventController.
                    requests.requestMatchers("/api/v1/admin/audit-log/**", "/api/v1/admin/failed-events/**").hasRole("ADMIN");
                    // What has ended, and the earlier versions of every record.
                    requests.requestMatchers("/api/v1/admin/archive/**", "/api/v1/admin/history/**").hasRole("SUPER_ADMIN");
                    rules.apply(requests);
                    requests.anyRequest().denyAll();
                })
                .oauth2ResourceServer(oauth2 -> oauth2.jwt(jwt ->
                        jwt.jwtAuthenticationConverter(new KeycloakJwtConverter())))
                .build();
    }

    /** Closed with the application, because it fetches the keys in the background. */
    @Bean(destroyMethod = "close")
    @ConditionalOnProperty("spring.security.oauth2.resourceserver.jwt.jwk-set-uri")
    JWKSetBasedJWKSource<SecurityContext> loginKeys(OAuth2ResourceServerProperties properties) {
        return LoginKeys.from(properties.getJwt().getJwkSetUri());
    }

    /** Only changes where the keys come from. Issuer, audience, type and times are still checked as Spring does. */
    @Bean
    @ConditionalOnProperty("spring.security.oauth2.resourceserver.jwt.jwk-set-uri")
    JwkSetUriJwtDecoderBuilderCustomizer loginKeysCustomizer(JWKSetBasedJWKSource<SecurityContext> loginKeys,
                                                             OAuth2ResourceServerProperties properties) {
        Set<JWSAlgorithm> algorithms = properties.getJwt().getJwsAlgorithms().stream()
                .map(JWSAlgorithm::parse).collect(Collectors.toSet());
        return decoder -> decoder.jwtProcessorCustomizer(processor ->
                processor.setJWSKeySelector(new JWSVerificationKeySelector<>(algorithms, loginKeys)));
    }

    @Bean
    @ConditionalOnMissingBean
    CurrentPrincipal currentPrincipal() {
        return new CurrentPrincipal();
    }
}
