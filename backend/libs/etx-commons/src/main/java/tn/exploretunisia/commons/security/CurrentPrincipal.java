package tn.exploretunisia.commons.security;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.util.Optional;
import java.util.UUID;

/** The authenticated caller, read from the validated access token. There is no fallback user. */
public class CurrentPrincipal {

    public UUID userId() {
        return UUID.fromString(subject());
    }

    /** The provider the caller acts for. Keycloak gets it when staff approve the application. */
    public UUID providerId() {
        String claim = token().getClaimAsString("provider_id");
        if (claim == null) {
            throw new AccessDeniedException("The token names no provider");
        }
        return UUID.fromString(claim);
    }

    /** Staff may also be a provider; they must not decide about themselves. */
    public boolean actsFor(UUID providerId) {
        return providerId.toString().equals(token().getClaimAsString("provider_id"));
    }

    /** The caller's address, only when Keycloak verified it. */
    public Optional<String> verifiedEmail() {
        return Boolean.TRUE.equals(token().getClaimAsBoolean("email_verified"))
                ? Optional.ofNullable(token().getClaimAsString("email"))
                : Optional.empty();
    }

    public String subject() {
        return token().getSubject();
    }

    private static Jwt token() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication instanceof JwtAuthenticationToken jwt) {
            return jwt.getToken();
        }
        throw new AuthenticationCredentialsNotFoundException("No authenticated user");
    }
}
