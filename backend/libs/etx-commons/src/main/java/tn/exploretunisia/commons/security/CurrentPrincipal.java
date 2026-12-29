package tn.exploretunisia.commons.security;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/** The authenticated caller, read from the validated access token. There is no fallback user. */
public class CurrentPrincipal {

    public UUID userId() {
        return UUID.fromString(subject());
    }

    /** The provider the caller acts for. Keycloak gets it when staff approve the application. */
    public UUID providerId() {
        return business("provider_id");
    }

    /** The hotel the caller acts for. Keycloak gets it when staff accept the partner. */
    public UUID partnerId() {
        return business("partner_id");
    }

    private static UUID business(String name) {
        String claim = token().getClaimAsString(name);
        if (claim == null) {
            throw new AccessDeniedException("The token has no " + name);
        }
        return UUID.fromString(claim);
    }

    /** Staff may also be a provider or have a hotel; they must not decide about themselves. */
    public boolean actsFor(UUID business) {
        return business.toString().equals(token().getClaimAsString("provider_id"))
                || business.toString().equals(token().getClaimAsString("partner_id"));
    }

    /** The caller's address, only when Keycloak verified it. */
    public Optional<String> verifiedEmail() {
        return Boolean.TRUE.equals(token().getClaimAsBoolean("email_verified"))
                ? Optional.ofNullable(token().getClaimAsString("email"))
                : Optional.empty();
    }

    /** When the person last typed their password; renewing the token does not change it. */
    public Optional<Instant> signedInAt() {
        return Optional.ofNullable(token().getClaimAsInstant("auth_time"));
    }

    /** The name in the login server. */
    public String firstName() {
        return token().getClaimAsString("given_name");
    }

    public String lastName() {
        return token().getClaimAsString("family_name");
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
