package tn.exploretunisia.identity.user.adapter.in.web.dto;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record UpdateUserRequest(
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
