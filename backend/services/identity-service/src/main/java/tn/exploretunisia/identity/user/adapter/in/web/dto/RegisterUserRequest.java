package tn.exploretunisia.identity.user.adapter.in.web.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * The Keycloak subject is deliberately not part of this request: it is read from the
 * authenticated token so a caller cannot register a profile for another identity.
 */
public record RegisterUserRequest(
        @NotBlank(message = "Email is required")
        @Email(message = "Email must be valid")
        String email,

        @Size(max = 100, message = "First name must be at most 100 characters")
        String firstName,

        @Size(max = 100, message = "Last name must be at most 100 characters")
        String lastName,

        @Pattern(regexp = "EN|FR|AR", message = "Language must be one of EN, FR, AR")
        String language
) {
}
