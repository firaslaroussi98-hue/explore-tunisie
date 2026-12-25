package tn.exploretunisia.gateway;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebExceptionHandler;
import reactor.core.publisher.Mono;

import java.net.ConnectException;
import java.nio.charset.StandardCharsets;

/** A service that does not answer is a temporary 503, not a fault of the gateway. Runs before Boot's handler (-1). */
@Component
@Order(-2)
class UnreachableServiceHandler implements WebExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(UnreachableServiceHandler.class);
    private static final byte[] PROBLEM = """
            {"type":"about:blank","title":"Service Unavailable","status":503,"code":"SERVICE_UNAVAILABLE"}"""
            .getBytes(StandardCharsets.UTF_8);

    @Override
    public Mono<Void> handle(ServerWebExchange exchange, Throwable error) {
        var response = exchange.getResponse();
        if (!(error instanceof ConnectException) || response.isCommitted()) {
            return Mono.error(error);
        }
        log.warn("Service unreachable: {}", error.getMessage());
        response.setStatusCode(HttpStatus.SERVICE_UNAVAILABLE);
        response.getHeaders().setContentType(MediaType.APPLICATION_PROBLEM_JSON);
        return response.writeWith(Mono.just(response.bufferFactory().wrap(PROBLEM)));
    }
}
