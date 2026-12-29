package tn.exploretunisia.identity.partner.adapter.in.web.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PartnerContactRequest(
        @NotBlank @Email @Size(max = 255) String contactEmail,
        @NotBlank @Size(max = 20) String phone,
        @NotBlank @Size(max = 500) String address
) {
}
