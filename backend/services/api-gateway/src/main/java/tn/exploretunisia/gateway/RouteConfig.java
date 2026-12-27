package tn.exploretunisia.gateway;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.cloud.gateway.filter.factory.TokenRelayGatewayFilterFactory;
import org.springframework.cloud.gateway.filter.ratelimit.KeyResolver;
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
                          String notification, String images, String backoffice, String web) {
    }

    @Bean
    RedisRateLimiter rateLimiter() {
        return new RedisRateLimiter(50, 100);
    }

    @Bean
    RouteLocator routes(RouteLocatorBuilder builder, Targets to, TokenRelayGatewayFilterFactory tokenRelay,
                        RedisRateLimiter limiter, KeyResolver callerKeyResolver) {
        Api api = new Api(tokenRelay, limiter, callerKeyResolver);
        RouteLocatorBuilder.Builder routes = builder.routes();
        api.route(routes, "payment", to.payment(), "/api/v1/payments/**", "/api/v1/webhooks/payments/*",
                "/api/v1/admin/payments/**", "/api/v1/admin/refunds", "/api/v1/admin/refunds/**",
                "/api/v1/provider/earnings", "/api/v1/provider/earnings/entries", "/api/v1/provider/earnings/months", "/api/v1/admin/earnings",
                "/api/v1/admin/earnings/**");
        api.route(routes, "review", to.review(), "/api/v1/activities/*/reviews",
                "/api/v1/activities/*/reviews/summary", "/api/v1/reviews", "/api/v1/reviews/**",
                "/api/v1/me/reviews", "/api/v1/bookings/*/review", "/api/v1/providers/*/reviews",
                "/api/v1/providers/*/reviews/summary", "/api/v1/provider/reviews", "/api/v1/provider/reviews/**",
                "/api/v1/admin/reviews/**", "/api/v1/admin/archive/reviews", "/api/v1/admin/archive/reviews/**");
        api.route(routes, "notification", to.notification(), "/api/v1/notifications", "/api/v1/notifications/**",
                "/api/v1/admin/failed-emails", "/api/v1/admin/failed-emails/**");
        api.route(routes, "booking", to.booking(), "/api/v1/activities/*/schedules", "/api/v1/activities/*/schedules/*",
                "/api/v1/provider/activities/*/schedules", "/api/v1/provider/schedules",
                "/api/v1/provider/schedules/**", "/api/v1/provider/bookings",
                "/api/v1/provider/bookings/**", "/api/v1/me/bookings", "/api/v1/bookings", "/api/v1/bookings/**",
                "/api/v1/admin/bookings/**", "/api/v1/admin/schedules/**");
        api.route(routes, "catalog", to.catalog(), "/api/v1/activities", "/api/v1/activities/*",
                "/api/v1/categories", "/api/v1/destinations", "/api/v1/destinations/*",
                "/api/v1/provider/activities", "/api/v1/provider/activities/**", "/api/v1/admin/activities",
                "/api/v1/admin/activities/**", "/api/v1/admin/categories", "/api/v1/admin/categories/*",
                "/api/v1/admin/destinations", "/api/v1/admin/destinations/*",
                "/api/v1/admin/archive/categories", "/api/v1/admin/archive/categories/**",
                "/api/v1/admin/archive/destinations", "/api/v1/admin/archive/destinations/**");
        api.route(routes, "identity", to.identity(), "/api/v1/me", "/api/v1/me/closure", "/api/v1/users/register",
                "/api/v1/me/provider-application", "/api/v1/me/provider-application/**",
                "/api/v1/providers/*", "/api/v1/provider/profile", "/api/v1/admin/provider-applications",
                "/api/v1/admin/provider-applications/**", "/api/v1/admin/providers/*/suspend",
                "/api/v1/admin/providers/*/reactivate", "/api/v1/admin/users/**",
                "/api/v1/admin/archive/accounts", "/api/v1/admin/archive/accounts/**");
        page(routes, "backoffice", to.backoffice(), "/backoffice", "/backoffice/**");
        // Resized photos. imgproxy only answers addresses that catalog-service signed.
        routes.route("images", r -> r.path("/images/**").and().method(HttpMethod.GET, HttpMethod.HEAD)
                .filters(f -> f.removeRequestHeader("Cookie").removeRequestHeader("Authorization").stripPrefix(1))
                .uri(to.images()));
        // Whatever is not an API, internal or operational path is a public page.
        routes.route("web", r -> r.path("/**")
                .and().not(p -> p.path("/api/**", "/internal/**", "/actuator/**"))
                .filters(f -> f.removeRequestHeader("Cookie").removeRequestHeader("Authorization"))
                .uri(to.web()));
        return routes.build();
    }

    /** Front-end servers never receive the session cookie. */
    private static void page(RouteLocatorBuilder.Builder routes, String id, String uri, String... paths) {
        routes.route(id, r -> r.path(paths)
                .filters(f -> f.removeRequestHeader("Cookie").removeRequestHeader("Authorization"))
                .uri(uri));
    }

    private record Api(TokenRelayGatewayFilterFactory tokenRelay, RedisRateLimiter limiter, KeyResolver caller) {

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
                            .requestRateLimiter(c -> c.setRateLimiter(limiter).setKeyResolver(caller))
                            .filter(new EndedLoginFilter())
                            .filter(tokenRelay.apply(c -> { })))
                    .uri(uri));
        }
    }
}
