package tn.exploretunisia.gateway;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilter;
import org.springframework.cloud.gateway.filter.factory.TokenRelayGatewayFilterFactory;
import org.springframework.cloud.gateway.filter.ratelimit.RedisRateLimiter;
import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;

import java.util.stream.Stream;

/**
 * The only paths reachable from outside. Order matters: a more specific path comes first.
 * Nothing under {@code /internal} is ever routed.
 */
@Configuration
@EnableConfigurationProperties(RouteConfig.Targets.class)
public class RouteConfig {

    @ConfigurationProperties("etx.routes")
    public record Targets(String catalog, String booking, String identity, String payment, String review,
                          String notification, String assistant, String images, String backoffice, String web) {
    }

    @Bean
    RedisRateLimiter rateLimiter() {
        RedisRateLimiter limiter = new RedisRateLimiter(1, 1);
        limiter.setIncludeHeaders(false);
        for (Limit limit : Limit.values()) {
            limiter.getConfig().put(limit.name(), limit.config());
        }
        return limiter;
    }

    @Bean
    RouteLocator routes(RouteLocatorBuilder builder, Targets to, TokenRelayGatewayFilterFactory tokenRelay,
                        Limiter limiter, VisitorKey visitors,
                        @Value("${etx.storage-public-url}") String storage, @Value("${etx.keycloak.public-url}") String keycloak) {
        Api api = new Api(tokenRelay, limiter);
        GatewayFilter pageLimit = (exchange, chain) ->
                limiter.limit(exchange, Limit.ofPage(exchange.getRequest()), () -> chain.filter(exchange));
        RouteLocatorBuilder.Builder routes = builder.routes();
        api.route(routes, "payment", to.payment(), "/api/v1/payments/**", "/api/v1/webhooks/payments/*",
                "/api/v1/admin/payments/**", "/api/v1/admin/refunds", "/api/v1/admin/refunds/**",
                "/api/v1/provider/earnings", "/api/v1/provider/earnings/entries", "/api/v1/provider/earnings/months",
                "/api/v1/provider/earnings/statement", "/api/v1/provider/payout-account", "/api/v1/admin/earnings",
                "/api/v1/admin/earnings/**", "/api/v1/partner/earnings", "/api/v1/partner/earnings/entries", "/api/v1/partner/earnings/months",
                "/api/v1/partner/payout-account", "/api/v1/admin/partner-earnings", "/api/v1/admin/partner-earnings/**", "/api/v1/euro-rate", "/api/v1/admin/euro-rates");
        api.route(routes, "review", to.review(), "/api/v1/activities/*/reviews",
                "/api/v1/activities/*/reviews/summary", "/api/v1/reviews", "/api/v1/reviews/**",
                "/api/v1/me/reviews", "/api/v1/bookings/*/review", "/api/v1/providers/*/reviews",
                "/api/v1/providers/*/reviews/summary", "/api/v1/provider/reviews", "/api/v1/provider/reviews/**",
                "/api/v1/admin/reviews/**", "/api/v1/admin/archive/reviews", "/api/v1/admin/archive/reviews/**");
        api.route(routes, "notification", to.notification(), "/api/v1/notifications", "/api/v1/notifications/**",
                "/api/v1/admin/failed-emails", "/api/v1/admin/failed-emails/**");
        api.route(routes, "booking", to.booking(), "/api/v1/activities/*/schedules", "/api/v1/activities/*/schedules/*", "/api/v1/cancellation-policies",
                "/api/v1/provider/activities/*/schedules", "/api/v1/provider/schedules",
                "/api/v1/provider/schedules/**", "/api/v1/provider/bookings",
                "/api/v1/provider/bookings/**", "/api/v1/me/bookings", "/api/v1/bookings", "/api/v1/bookings/**",
                "/api/v1/admin/bookings/**", "/api/v1/admin/schedules/**");
        api.route(routes, "catalog", to.catalog(), "/api/v1/activities", "/api/v1/activities/*",
                "/api/v1/categories", "/api/v1/regions", "/api/v1/regions/*", "/api/v1/destinations", "/api/v1/destinations/*",
                "/api/v1/provider/activities", "/api/v1/provider/activities/**", "/api/v1/admin/activities",
                "/api/v1/admin/activities/**", "/api/v1/admin/categories", "/api/v1/admin/categories/*",
                "/api/v1/admin/regions", "/api/v1/admin/regions/*",
                "/api/v1/admin/destinations", "/api/v1/admin/destinations/*", "/api/v1/admin/destinations/*/photos",
                "/api/v1/admin/destinations/*/photos/*", "/api/v1/admin/destinations/*/photos/*/complete",
                "/api/v1/admin/archive/categories", "/api/v1/admin/archive/categories/**",
                "/api/v1/admin/archive/regions", "/api/v1/admin/archive/regions/**",
                "/api/v1/admin/archive/destinations", "/api/v1/admin/archive/destinations/**");
        api.route(routes, "identity", to.identity(), "/api/v1/me", "/api/v1/me/closure", "/api/v1/users/register",
                "/api/v1/me/provider-application", "/api/v1/me/provider-application/**",
                "/api/v1/providers/*", "/api/v1/provider/profile", "/api/v1/provider/stays-application", "/api/v1/provider/stays-application/**",
                "/api/v1/admin/provider-applications",
                "/api/v1/admin/provider-applications/**", "/api/v1/admin/providers/*/suspend",
                "/api/v1/admin/providers/*/reactivate", "/api/v1/admin/providers/*/stays/withdraw", "/api/v1/admin/provider-names",
                "/api/v1/partners/*", "/api/v1/me/partner-application", "/api/v1/partner/profile",
                "/api/v1/admin/partners", "/api/v1/admin/partners/**",
                "/api/v1/admin/providers/*/name/*", "/api/v1/admin/users/**",
                "/api/v1/admin/archive/accounts", "/api/v1/admin/archive/accounts/**");
        // Needs no login, so the assistant never learns who is writing.
        routes.route("assistant", r -> r.path("/api/v1/assistant/messages").and().method(HttpMethod.POST)
                .filters(f -> f.removeRequestHeader("Cookie").removeRequestHeader("Authorization")
                        .filter((exchange, chain) -> limiter.limit(exchange, Limit.ofApi(exchange.getRequest()), () -> chain.filter(exchange)))
                        .removeRequestHeader(VisitorKey.HEADER).filter(new BodyLimitFilter()))
                .uri(to.assistant()));
        // Front-end servers never receive the session cookie.
        routes.route("backoffice", r -> r.path("/backoffice", "/backoffice/**")
                .filters(f -> f.removeRequestHeader("Cookie").removeRequestHeader("Authorization").removeRequestHeader(VisitorKey.HEADER)
                        .filter(pageLimit).filter(new BackofficePolicyFilter(storage, keycloak)))
                .uri(to.backoffice()));
        // Resized photos. imgproxy only answers addresses that catalog-service signed.
        routes.route("images", r -> r.path("/images/**").and().method(HttpMethod.GET, HttpMethod.HEAD)
                .filters(f -> f.removeRequestHeader("Cookie").removeRequestHeader("Authorization").removeRequestHeader(VisitorKey.HEADER)
                        .filter(pageLimit).stripPrefix(1))
                .uri(to.images()));
        // Whatever is not an API, internal or operational path is a public page.
        routes.route("web", r -> r.path("/**")
                .and().not(p -> p.path("/api/**", "/internal/**", "/actuator/**"))
                .filters(f -> f.removeRequestHeader("Cookie").removeRequestHeader("Authorization").filter(pageLimit)
                        .filter((exchange, chain) -> chain.filter(exchange.mutate().request(request ->
                                request.headers(headers -> visitors.passOn(exchange.getRequest(), headers))).build())))
                .uri(to.web()));
        return routes.build();
    }

    private record Api(TokenRelayGatewayFilterFactory tokenRelay, Limiter limiter) {

        /** Every service also answers for its own audit log, history and failed events. */
        void route(RouteLocatorBuilder.Builder routes, String id, String uri, String... paths) {
            String[] all = Stream.concat(Stream.of("/api/v1/admin/audit-log/" + id + "-service",
                    "/api/v1/admin/history/" + id + "-service",
                    "/api/v1/admin/failed-events/" + id + "-service",
                    "/api/v1/admin/failed-events/" + id + "-service/**"), Stream.of(paths)).toArray(String[]::new);
            routes.route(id, r -> r.path(all)
                    .filters(f -> f
                            .removeRequestHeader("Cookie")
                            // Only the token of the server-side session is ever forwarded.
                            .removeRequestHeader("Authorization")
                            .filter((exchange, chain) -> limiter.limit(exchange, Limit.ofApi(exchange.getRequest()), () -> chain.filter(exchange)))
                            .removeRequestHeader(VisitorKey.HEADER)
                            .filter(new BodyLimitFilter())
                            .filter(new EndedLoginFilter())
                            .filter(tokenRelay.apply(c -> { })))
                    .uri(uri));
        }
    }
}
