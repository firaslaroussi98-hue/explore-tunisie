package tn.exploretunisia.gateway;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.oauth2.client.registration.ReactiveClientRegistrationRepository;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizationRequestCustomizers;
import org.springframework.security.oauth2.client.web.server.DefaultServerOAuth2AuthorizationRequestResolver;
import org.springframework.security.oauth2.client.web.server.ServerOAuth2AuthorizationRequestResolver;
import org.springframework.security.oauth2.client.web.server.ServerOAuth2AuthorizedClientRepository;
import org.springframework.security.oauth2.client.web.server.WebSessionServerOAuth2AuthorizedClientRepository;
import org.springframework.security.oauth2.core.endpoint.OAuth2AuthorizationRequest;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.security.web.server.authentication.HttpStatusServerEntryPoint;
import org.springframework.security.web.server.authentication.logout.DelegatingServerLogoutHandler;
import org.springframework.security.web.server.authentication.logout.SecurityContextServerLogoutHandler;
import org.springframework.security.web.server.authentication.logout.ServerLogoutSuccessHandler;
import org.springframework.security.web.server.authentication.logout.WebSessionServerLogoutHandler;
import org.springframework.security.web.server.csrf.CookieServerCsrfTokenRepository;
import org.springframework.security.web.server.csrf.CsrfToken;
import org.springframework.security.web.server.csrf.CsrfWebFilter;
import org.springframework.security.web.server.csrf.ServerCsrfTokenRequestAttributeHandler;
import org.springframework.security.web.server.header.CrossOriginOpenerPolicyServerHttpHeadersWriter.CrossOriginOpenerPolicy;
import org.springframework.security.web.server.header.CrossOriginResourcePolicyServerHttpHeadersWriter.CrossOriginResourcePolicy;
import org.springframework.security.web.server.header.ReferrerPolicyServerHttpHeadersWriter.ReferrerPolicy;
import org.springframework.security.web.server.util.matcher.NegatedServerWebExchangeMatcher;
import org.springframework.security.web.server.util.matcher.AndServerWebExchangeMatcher;
import org.springframework.security.web.server.util.matcher.ServerWebExchangeMatchers;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.util.UriComponentsBuilder;
import reactor.core.publisher.Mono;

import java.net.URI;

/**
 * The gateway is the OAuth 2.0 client: tokens live in the server-side session and the browser
 * only holds an HttpOnly cookie. Services still validate the forwarded token themselves.
 */
@Configuration
@EnableWebFluxSecurity
public class SecurityConfig {

    private static final String WEBHOOKS = "/api/v1/webhooks/payments/*";

    @Bean
    SecurityWebFilterChain securityWebFilterChain(ServerHttpSecurity http,
                                                  ServerOAuth2AuthorizationRequestResolver authorizationRequests,
                                                  ServerLogoutSuccessHandler logoutSuccess) {
        CookieServerCsrfTokenRepository csrfCookie = CookieServerCsrfTokenRepository.withHttpOnlyFalse();
        // The prefix keeps another site under the same domain from setting a token of its own.
        csrfCookie.setCookieName("__Host-XSRF-TOKEN");
        csrfCookie.setCookieCustomizer(cookie -> cookie.sameSite("Lax").path("/").secure(true));

        return http
                .csrf(csrf -> csrf
                        .csrfTokenRepository(csrfCookie)
                        // The page reads the cookie and sends it back as X-XSRF-TOKEN.
                        .csrfTokenRequestHandler(new ServerCsrfTokenRequestAttributeHandler())
                        // Webhooks carry no cookie; payment-service verifies their signature.
                        .requireCsrfProtectionMatcher(new AndServerWebExchangeMatcher(
                                CsrfWebFilter.DEFAULT_CSRF_MATCHER,
                                new NegatedServerWebExchangeMatcher(
                                        ServerWebExchangeMatchers.pathMatchers(HttpMethod.POST, WEBHOOKS)))))
                .authorizeExchange(exchange -> exchange
                        .pathMatchers("/actuator/health", "/actuator/health/**").permitAll()
                        .pathMatchers("/actuator/**", "/internal/**").denyAll()
                        .pathMatchers(HttpMethod.POST, WEBHOOKS, "/api/v1/assistant/messages").permitAll()
                        .pathMatchers(HttpMethod.GET,
                                "/api/v1/session",
                                "/api/v1/activities", "/api/v1/activities/**",
                                "/api/v1/categories",
                                "/api/v1/regions", "/api/v1/regions/*", "/api/v1/euro-rate",
                                "/api/v1/destinations", "/api/v1/destinations/*",
                                "/api/v1/partners/*", "/api/v1/providers/*", "/api/v1/providers/*/reviews",
                                "/api/v1/providers/*/reviews/summary", "/api/v1/cancellation-policies").permitAll()
                        .pathMatchers("/api/**").authenticated()
                        // Pages hold no data of their own: everything personal comes from the API.
                        .pathMatchers(HttpMethod.GET, "/**").permitAll()
                        .pathMatchers(HttpMethod.HEAD, "/**").permitAll()
                        .anyExchange().denyAll())
                .oauth2Login(login -> login
                        .authorizationRequestResolver(authorizationRequests)
                        .authenticationSuccessHandler(new LoginController.ReturnToSuccessHandler())
                        .authenticationFailureHandler(new LoginFailureHandler()))
                // An API call without a session gets 401, never a redirect to a login page.
                .exceptionHandling(errors -> errors
                        .authenticationEntryPoint(new HttpStatusServerEntryPoint(HttpStatus.UNAUTHORIZED)))
                .logout(logout -> logout
                        // The default only forgets the user; the tokens would stay in the session.
                        .logoutHandler(new DelegatingServerLogoutHandler(
                                new SecurityContextServerLogoutHandler(), new WebSessionServerLogoutHandler()))
                        .logoutSuccessHandler(logoutSuccess))
                .headers(headers -> headers
                        .frameOptions(frame -> frame.mode(
                                org.springframework.security.web.server.header.XFrameOptionsServerHttpHeadersWriter
                                        .Mode.DENY))
                        // For answers without a policy of their own: they are data, not pages.
                        .contentSecurityPolicy(csp -> csp.policyDirectives(
                                "default-src 'none'; base-uri 'none'; form-action 'none'; frame-ancestors 'none'"))
                        .referrerPolicy(referrer -> referrer.policy(ReferrerPolicy.SAME_ORIGIN))
                        .permissionsPolicy(permissions -> permissions.policy(
                                "camera=(), microphone=(), geolocation=(), payment=(), usb=(), display-capture=()"))
                        .crossOriginOpenerPolicy(opener -> opener.policy(CrossOriginOpenerPolicy.SAME_ORIGIN))
                        .crossOriginResourcePolicy(resource -> resource.policy(CrossOriginResourcePolicy.SAME_ORIGIN))
                        // Services and the web server decide their own caching.
                        .cache(ServerHttpSecurity.HeaderSpec.CacheSpec::disable))
                .build();
    }

    @Bean
    ServerOAuth2AuthorizationRequestResolver authorizationRequestResolver(
            ReactiveClientRegistrationRepository clients) {
        DefaultServerOAuth2AuthorizationRequestResolver resolver =
                new DefaultServerOAuth2AuthorizationRequestResolver(clients);
        resolver.setAuthorizationRequestCustomizer(OAuth2AuthorizationRequestCustomizers.withPkce());
        return new WithAction(resolver);
    }

    /** Adds the known {@link LoginAction} of the request. */
    private record WithAction(ServerOAuth2AuthorizationRequestResolver resolver) implements ServerOAuth2AuthorizationRequestResolver {

        @Override
        public Mono<OAuth2AuthorizationRequest> resolve(ServerWebExchange exchange) {
            return resolver.resolve(exchange).map(request -> with(request, exchange));
        }

        @Override
        public Mono<OAuth2AuthorizationRequest> resolve(ServerWebExchange exchange, String clientRegistrationId) {
            return resolver.resolve(exchange, clientRegistrationId).map(request -> with(request, exchange));
        }

        private static OAuth2AuthorizationRequest with(OAuth2AuthorizationRequest request, ServerWebExchange exchange) {
            return LoginAction.of(exchange.getRequest().getQueryParams().getFirst(LoginAction.PARAMETER))
                    .map(action -> OAuth2AuthorizationRequest.from(request).additionalParameters(action::addTo).build())
                    .orElse(request);
        }
    }

    /** Tokens stay in the session (Valkey), so they survive a restart and end with the session. */
    @Bean
    ServerOAuth2AuthorizedClientRepository authorizedClientRepository() {
        return new WebSessionServerOAuth2AuthorizedClientRepository();
    }

    /** Also ends the Keycloak session, otherwise the next login would be silent. */
    @Bean
    ServerLogoutSuccessHandler logoutSuccessHandler(@Value("${etx.keycloak.logout-uri}") String logoutUri) {
        return (webFilterExchange, authentication) -> {
            var request = webFilterExchange.getExchange().getRequest();
            URI self = request.getURI();
            UriComponentsBuilder target = UriComponentsBuilder.fromUriString(logoutUri)
                    .queryParam("client_id", "explore-tunisia-gateway")
                    .queryParam("post_logout_redirect_uri", self.getScheme() + "://" + self.getAuthority() + "/");
            if (authentication != null && authentication.getPrincipal() instanceof OidcUser user) {
                target.queryParam("id_token_hint", user.getIdToken().getTokenValue());
            }
            var response = webFilterExchange.getExchange().getResponse();
            response.setStatusCode(HttpStatus.SEE_OTHER);
            response.getHeaders().setLocation(target.encode().build().toUri());
            return response.setComplete();
        };
    }

    /** Creating the CSRF token is lazy in WebFlux; subscribing writes the cookie. */
    @Bean
    @Order(0)
    WebFilter csrfCookieFilter() {
        return (exchange, chain) -> {
            // Photos may be cached for everybody, so they never carry a cookie.
            if (exchange.getRequest().getPath().value().startsWith("/images/")) {
                return chain.filter(exchange);
            }
            Mono<CsrfToken> token = exchange.getAttributeOrDefault(CsrfToken.class.getName(), Mono.empty());
            return token.then(chain.filter(exchange));
        };
    }
}
