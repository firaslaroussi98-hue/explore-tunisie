package tn.exploretunisia.gateway;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.server.WebFilterExchange;
import org.springframework.security.web.server.authentication.ServerAuthenticationFailureHandler;
import reactor.core.publisher.Mono;


/** Stops at a page. Spring's default starts the login again, which loops while Keycloak is signed in. */
class LoginFailureHandler implements ServerAuthenticationFailureHandler {

    private static final Logger log = LoggerFactory.getLogger(LoginFailureHandler.class);
    private static final byte[] PAGE = SmallPage.of("La connexion a échoué. Veuillez réessayer.",
            "فشل تسجيل الدخول. يرجى المحاولة مرة أخرى.", "Sign-in failed. Please try again.");

    @Override
    public Mono<Void> onAuthenticationFailure(WebFilterExchange exchange, AuthenticationException error) {
        log.warn("Login failed: {}", error.getMessage());
        var response = exchange.getExchange().getResponse();
        response.setStatusCode(HttpStatus.UNAUTHORIZED);
        response.getHeaders().setContentType(SmallPage.TYPE);
        return response.writeWith(Mono.just(response.bufferFactory().wrap(PAGE)));
    }
}
