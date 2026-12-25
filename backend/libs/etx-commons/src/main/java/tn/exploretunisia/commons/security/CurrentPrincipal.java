package tn.exploretunisia.commons.security;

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

    /** The provider the caller acts for: the {@code provider_id} claim, or the user itself. */
    public UUID providerId() {
        String claim = token().getClaimAsString("provider_id");
        return claim != null ? UUID.fromString(claim) : userId();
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
