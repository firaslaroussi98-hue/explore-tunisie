package tn.exploretunisia.identity.shared.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Extracts the current authenticated principal from the Spring Security context.
 * In development mode with SECURITY_ENABLED=false, returns the configured dev user ID.
 */
@Component
public class CurrentPrincipal {

    private final boolean securityEnabled;
    private final UUID devUserId;

    public CurrentPrincipal(
            @Value("${etx.security.enabled:true}") boolean securityEnabled,
            @Value("${etx.security.dev-user-id:00000000-0000-0000-0000-000000000001}") UUID devUserId) {
        this.securityEnabled = securityEnabled;
        this.devUserId = devUserId;
    }

    public UUID userId() {
        if (!securityEnabled) {
            return devUserId;
        }
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated()) {
            throw new IllegalStateException("No authenticated principal");
        }
        // Extract from JWT 'sub' claim (Keycloak user ID)
        if (auth.getPrincipal() instanceof Jwt jwt) {
            String sub = jwt.getSubject();
            if (sub != null) {
                return UUID.fromString(sub);
            }
        }
        // Fallback: use the authentication name
        return UUID.fromString(auth.getName());
    }

    public boolean isSecurityEnabled() {
        return securityEnabled;
    }
}