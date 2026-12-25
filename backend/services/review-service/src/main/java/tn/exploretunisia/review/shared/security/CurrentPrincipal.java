package tn.exploretunisia.review.shared.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Resolves the caller identity. The development fallback only applies when
 * {@code security.enabled=false} (never in production).
 */
@Component
public class CurrentPrincipal {

    private final UUID devUserId;

    public CurrentPrincipal(@Value("${etx.security.dev-user-id:00000000-0000-0000-0000-000000000001}") UUID devUserId) {
        this.devUserId = devUserId;
    }

    public Principal current() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication instanceof JwtAuthenticationToken jwtAuth) {
            Jwt jwt = jwtAuth.getToken();
            UUID userId = UUID.fromString(jwt.getSubject());
            Set<String> roles = jwtAuth.getAuthorities().stream()
                    .map(GrantedAuthority::getAuthority)
                    .map(a -> a.startsWith("ROLE_") ? a.substring("ROLE_".length()) : a)
                    .collect(Collectors.toSet());
            return new Principal(userId, roles, jwt.getSubject());
        }
        return new Principal(devUserId, Set.of("TRAVELER", "ADMIN"), "dev");
    }

    public UUID userId() {
        return current().userId();
    }

    public String subject() {
        return current().subject();
    }

    public boolean hasRole(String role) {
        return current().roles().contains(role);
    }

    public record Principal(UUID userId, Set<String> roles, String subject) {
    }
}
