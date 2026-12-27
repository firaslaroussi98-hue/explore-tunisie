package tn.exploretunisia.gateway;

import io.lettuce.core.RedisException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.annotation.Order;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.client.ClientAuthorizationException;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClientRequestException;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebExceptionHandler;
import reactor.core.publisher.Mono;
import reactor.netty.internal.shaded.reactor.pool.PoolAcquirePendingLimitException;
import reactor.netty.internal.shaded.reactor.pool.PoolAcquireTimeoutException;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/** A service that does not answer, or has no free connection, is a temporary 503, not a fault of the gateway. Runs before Boot's handler (-1). */
@Component
@Order(-2)
class UnreachableServiceHandler implements WebExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(UnreachableServiceHandler.class);
    private static final byte[] PROBLEM = """
            {"type":"about:blank","title":"Service Unavailable","status":503,"code":"SERVICE_UNAVAILABLE"}"""
            .getBytes(StandardCharsets.UTF_8);
    private static final byte[] PAGE = """
            <!DOCTYPE html><html lang="fr"><meta charset="utf-8"><meta name="viewport" content="width=device-width"><title>Explore Tunisia</title>
            <p>Le site ne répond pas pour le moment. Réessayez dans quelques instants.
            <p lang="ar" dir="rtl">الموقع لا يستجيب حاليًا. أعد المحاولة بعد لحظات.
            <p lang="en">The site is not answering right now. Try again in a moment."""
            .getBytes(StandardCharsets.UTF_8);

    @Override
    public Mono<Void> handle(ServerWebExchange exchange, Throwable error) {
        var response = exchange.getResponse();
        if (!temporary(error) || response.isCommitted()) {
            return Mono.error(error);
        }
        log.warn("Service unreachable: {}", error.getMessage());
        response.setStatusCode(HttpStatus.SERVICE_UNAVAILABLE);
        response.getHeaders().set("Retry-After", "5");
        boolean person = exchange.getRequest().getHeaders().getAccept().stream().anyMatch(MediaType.TEXT_HTML::equalsTypeAndSubtype);
        response.getHeaders().setContentType(person ? new MediaType(MediaType.TEXT_HTML, StandardCharsets.UTF_8) : MediaType.APPLICATION_PROBLEM_JSON);
        return response.writeWith(Mono.just(response.bufferFactory().wrap(person ? PAGE : PROBLEM)));
    }

    /** Not to be reached, gone before its answer, or all its connections are taken. Valkey, with the logins, counts too, and Keycloak. */
    private static boolean temporary(Throwable error) {
        return error instanceof IOException || error instanceof DataAccessException || error instanceof RedisException
                || error instanceof WebClientRequestException || error instanceof ClientAuthorizationException
                || error instanceof PoolAcquireTimeoutException || error instanceof PoolAcquirePendingLimitException;
    }
}
