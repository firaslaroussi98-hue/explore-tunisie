package tn.exploretunisia.identity.provider.adapter.in.web.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import tn.exploretunisia.identity.provider.application.ProviderApplicationService;

public record SaveApplicationRequest(
        @NotBlank @Size(max = 255) String businessName,
        @NotBlank @Email @Size(max = 255) String contactEmail,
        @NotBlank @Size(max = 20) String phone,
        @NotBlank @Size(max = 500) String address,
        @NotBlank @Size(max = 40) String registrationNumber,
        @Size(max = 4000) String description,
        @NotNull Boolean offersSeaActivities
) {
    public ProviderApplicationService.Business toBusiness() {
        return new ProviderApplicationService.Business(businessName.strip(), contactEmail.strip(), phone.strip(),
                address.strip(), registrationNumber.strip(), description == null ? "" : description.strip(),
                offersSeaActivities);
    }
}
