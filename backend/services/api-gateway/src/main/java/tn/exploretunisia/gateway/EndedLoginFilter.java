package tn.exploretunisia.gateway;

import org.springframework.cloud.gateway.filter.GatewayFilter;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.client.ClientAuthorizationException;
import org.springframework.security.oauth2.client.ClientAuthorizationRequiredException;
import org.springframework.security.oauth2.core.OAuth2ErrorCodes;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebSession;
import reactor.core.publisher.Mono;

/**
 * Keycloak no longer renews the token: it expired, or an administrator ended the login. The session
 * here ends too, so the page offers to sign in again and public data stays readable. When Keycloak only fails for a moment, the
 * session stays and {@link UnreachableServiceHandler} answers.
 */
class EndedLoginFilter implements GatewayFilter {

    private static boolean ended(Throwable error) {
        return error instanceof ClientAuthorizationRequiredException
                || error instanceof ClientAuthorizationException refused && OAuth2ErrorCodes.INVALID_GRANT.equals(refused.getError().getErrorCode());
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        return chain.filter(exchange).onErrorResume(EndedLoginFilter::ended, error ->
                exchange.getSession().flatMap(WebSession::invalidate).then(Mono.defer(() -> {
                    exchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
                    return exchange.getResponse().setComplete();
                })));
    }
}
