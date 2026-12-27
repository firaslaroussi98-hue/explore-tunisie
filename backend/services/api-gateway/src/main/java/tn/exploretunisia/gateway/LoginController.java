package tn.exploretunisia.gateway;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.web.server.DefaultServerRedirectStrategy;
import org.springframework.security.web.server.WebFilterExchange;
import org.springframework.security.web.server.authentication.ServerAuthenticationSuccessHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.WebSession;
import reactor.core.publisher.Mono;

import java.net.URI;
import java.util.List;
import java.util.regex.Pattern;

/** Login entry point and the little a page needs to know about the current session. */
@RestController
public class LoginController {

    private static final String RETURN_TO = "etx.returnTo";
    /** Same-site absolute paths only, so login can never redirect to another host. */
    private static final Pattern SAFE_PATH = Pattern.compile("/(?:[A-Za-z0-9_~.-][A-Za-z0-9_~./%-]*)?(?:\\?[A-Za-z0-9_~./%=&+-]*)?");

    @GetMapping("/login")
    Mono<ResponseEntity<Void>> login(@RequestParam(defaultValue = "/") String returnTo, @RequestParam(required = false) String action,
                                     WebSession session) {
        session.getAttributes().put(RETURN_TO, safePath(returnTo));
        String suffix = LoginAction.of(action).map(known -> "?" + LoginAction.PARAMETER + "=" + action).orElse("");
        return Mono.just(ResponseEntity.status(HttpStatus.FOUND)
                .location(URI.create("/oauth2/authorization/keycloak" + suffix)).build());
    }

    @GetMapping("/api/v1/session")
    ResponseEntity<SessionInfo> session(@AuthenticationPrincipal OidcUser user) {
        SessionInfo info = user == null
                ? new SessionInfo(false, null, List.of())
                : new SessionInfo(true, user.getFullName(), roles(user));
        return ResponseEntity.ok().header("Cache-Control", "no-store").body(info);
    }

    static String safePath(String candidate) {
        return SAFE_PATH.matcher(candidate).matches() ? candidate : "/";
    }

    private static List<String> roles(OidcUser user) {
        List<String> roles = user.getClaimAsStringList("roles");
        return roles == null ? List.of() : roles;
    }

    /** Never contains a token. Roles only decide what the page shows; services enforce them. */
    record SessionInfo(boolean authenticated, String name, List<String> roles) {
    }

    static class ReturnToSuccessHandler implements ServerAuthenticationSuccessHandler {

        private final DefaultServerRedirectStrategy redirects = new DefaultServerRedirectStrategy();

        @Override
        public Mono<Void> onAuthenticationSuccess(WebFilterExchange exchange, Authentication authentication) {
            return exchange.getExchange().getSession().flatMap(session -> {
                Object target = session.getAttributes().remove(RETURN_TO);
                return redirects.sendRedirect(exchange.getExchange(),
                        URI.create(target instanceof String path ? path : "/"));
            });
        }
    }
}
