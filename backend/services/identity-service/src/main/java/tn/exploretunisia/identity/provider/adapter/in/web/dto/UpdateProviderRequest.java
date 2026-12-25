package tn.exploretunisia.identity.provider.adapter.in.web.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Size;

public record UpdateProviderRequest(
        @Size(max = 255, message = "Business name must be at most 255 characters")
        String businessName,

        @Email(message = "Contact email must be valid")
        String contactEmail,

        @Size(max = 20, message = "Phone must be at most 20 characters")
        String phone,

        @Size(max = 500, message = "Address must be at most 500 characters")
        String address,

        @Size(max = 4000, message = "Description must be at most 4000 characters")
        String description
) {
}
