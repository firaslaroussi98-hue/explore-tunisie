package tn.exploretunisia.gateway;

import org.springframework.cloud.gateway.filter.GatewayFilter;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * What a page of the back office may load: only our own files, and uploads to the storage. The public site sends a
 * policy of its own, with a new number for each page.
 */
class BackofficePolicyFilter implements GatewayFilter {

    static final String HEADER = "Content-Security-Policy";

    private final String policy;

    BackofficePolicyFilter(String storage, String keycloak) {
        this.policy = "default-src 'none'; script-src 'self'; style-src 'self'; font-src 'self'; img-src 'self' data:; "
                + "connect-src 'self' " + storage + "; form-action 'self' " + keycloak + "; base-uri 'none'; frame-ancestors 'none'";
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        return chain.filter(exchange).then(Mono.fromRunnable(() -> {
            // The development server sends a wider one, for live reloading.
            if (!exchange.getResponse().getHeaders().containsHeader(HEADER)) {
                exchange.getResponse().getHeaders().set(HEADER, policy);
            }
        }));
    }
}
