package tn.exploretunisia.identity.user.adapter.in.web.dto;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * The Keycloak subject and the email are deliberately not part of this request: they are read from
 * the token, so a caller cannot use the identity or the address of someone else.
 */
public record RegisterUserRequest(
        @Size(max = 100, message = "First name must be at most 100 characters")
        @Pattern(regexp = PersonName.ALLOWED, message = "The name has a character that is not allowed")
        String firstName,

        @Size(max = 100, message = "Last name must be at most 100 characters")
        @Pattern(regexp = PersonName.ALLOWED, message = "The name has a character that is not allowed")
        String lastName,

        @Pattern(regexp = "EN|FR|AR", message = "Language must be one of EN, FR, AR")
        String language
) {
}
