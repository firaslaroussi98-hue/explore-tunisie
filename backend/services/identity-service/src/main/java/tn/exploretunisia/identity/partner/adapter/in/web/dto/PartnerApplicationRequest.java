package tn.exploretunisia.identity.partner.adapter.in.web.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import tn.exploretunisia.identity.partner.domain.PartnerProfile;

public record PartnerApplicationRequest(
        @NotBlank @Size(max = 255) String name,
        @NotBlank @Email @Size(max = 255) String contactEmail,
        @NotBlank @Size(max = 20) String phone,
        @NotBlank @Size(max = 500) String address,
        @NotBlank @Size(max = 40) String registrationNumber
) {
    public PartnerProfile.Details toDetails() {
        return new PartnerProfile.Details(name.strip(), contactEmail.strip(), phone.strip(), address.strip(), registrationNumber.strip());
    }
}
