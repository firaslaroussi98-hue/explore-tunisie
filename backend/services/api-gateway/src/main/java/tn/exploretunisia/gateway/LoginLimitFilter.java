package tn.exploretunisia.gateway;

import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

/** Each start of a login makes a session and a call to Keycloak. Runs before Spring Security, which answers these paths. */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
class LoginLimitFilter implements WebFilter {

    private final Limiter limiter;

    LoginLimitFilter(Limiter limiter) {
        this.limiter = limiter;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        String path = exchange.getRequest().getPath().value();
        boolean login = path.equals("/login") || path.startsWith("/login/") || path.startsWith("/oauth2/") || path.equals("/logout");
        return login ? limiter.limitVisitor(exchange, Limit.LOGIN, () -> chain.filter(exchange)) : chain.filter(exchange);
    }
}
