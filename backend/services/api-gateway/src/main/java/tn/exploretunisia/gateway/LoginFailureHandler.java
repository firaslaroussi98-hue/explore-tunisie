package tn.exploretunisia.gateway;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.server.WebFilterExchange;
import org.springframework.security.web.server.authentication.ServerAuthenticationFailureHandler;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;

/** Stops at a page. Spring's default starts the login again, which loops while Keycloak is signed in. */
class LoginFailureHandler implements ServerAuthenticationFailureHandler {

    private static final Logger log = LoggerFactory.getLogger(LoginFailureHandler.class);
    private static final byte[] PAGE = """
            <!doctype html>
            <html lang="fr">
            <head><meta charset="utf-8"><meta name="viewport" content="width=device-width">
            <title>Explore Tunisia</title></head>
            <body>
            <p>La connexion a échoué. Veuillez réessayer.</p>
            <p lang="ar" dir="rtl">فشل تسجيل الدخول. يرجى المحاولة مرة أخرى.</p>
            <p lang="en">Sign-in failed. Please try again.</p>
            <p><a href="/">Explore Tunisia</a></p>
            </body>
            </html>
            """.getBytes(StandardCharsets.UTF_8);

    @Override
    public Mono<Void> onAuthenticationFailure(WebFilterExchange exchange, AuthenticationException error) {
        log.warn("Login failed: {}", error.getMessage());
        var response = exchange.getExchange().getResponse();
        response.setStatusCode(HttpStatus.UNAUTHORIZED);
        response.getHeaders().setContentType(new MediaType(MediaType.TEXT_HTML, StandardCharsets.UTF_8));
        return response.writeWith(Mono.just(response.bufferFactory().wrap(PAGE)));
    }
}
