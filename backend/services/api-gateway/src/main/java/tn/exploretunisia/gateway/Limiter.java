package tn.exploretunisia.gateway;

import org.springframework.cloud.gateway.filter.ratelimit.RateLimiter;
import org.springframework.cloud.gateway.filter.ratelimit.RedisRateLimiter;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.util.function.Supplier;

/** Counts in Valkey. When Valkey is down requests pass: nobody can be signed in then, so only public pages are left. */
@Component
class Limiter {

    private static final byte[] PROBLEM = """
            {"type":"about:blank","title":"Too Many Requests","status":429,"code":"TOO_MANY_REQUESTS"}"""
            .getBytes(StandardCharsets.UTF_8);

    private final RateLimiter<RedisRateLimiter.Config> counter;
    private final VisitorKey visitors;

    Limiter(RedisRateLimiter counter, VisitorKey visitors) {
        this.counter = counter;
        this.visitors = visitors;
    }

    /** A signed-in person is counted by account, everybody else by address. */
    Mono<Void> limit(ServerWebExchange exchange, Limit limit, Supplier<Mono<Void>> next) {
        return exchange.getPrincipal()
                .filter(OAuth2AuthenticationToken.class::isInstance)
                .map(person -> "account:" + person.getName())
                .switchIfEmpty(Mono.fromSupplier(() -> visitor(exchange)))
                .flatMap(who -> count(exchange, limit, who, next));
    }

    Mono<Void> limitVisitor(ServerWebExchange exchange, Limit limit, Supplier<Mono<Void>> next) {
        return count(exchange, limit, visitor(exchange), next);
    }

    private String visitor(ServerWebExchange exchange) {
        return "visitor:" + visitors.of(exchange.getRequest());
    }

    private Mono<Void> count(ServerWebExchange exchange, Limit limit, String who, Supplier<Mono<Void>> next) {
        return counter.isAllowed(limit.name(), limit.name() + ":" + who)
                .flatMap(answer -> answer.isAllowed() ? next.get() : refuse(exchange));
    }

    private static Mono<Void> refuse(ServerWebExchange exchange) {
        var response = exchange.getResponse();
        response.setStatusCode(HttpStatus.TOO_MANY_REQUESTS);
        response.getHeaders().set("Retry-After", "5");
        boolean page = exchange.getRequest().getHeaders().getAccept().stream().anyMatch(MediaType.TEXT_HTML::equalsTypeAndSubtype);
        byte[] body = page ? SmallPage.of("Trop de demandes. Attendez quelques secondes, puis réessayez.",
                "طلبات كثيرة. انتظر بضع ثوانٍ ثم حاول مرة أخرى.", "Too many requests. Wait a few seconds, then try again.") : PROBLEM;
        response.getHeaders().setContentType(page ? SmallPage.TYPE : MediaType.APPLICATION_PROBLEM_JSON);
        return response.writeWith(Mono.just(response.bufferFactory().wrap(body)));
    }
}
