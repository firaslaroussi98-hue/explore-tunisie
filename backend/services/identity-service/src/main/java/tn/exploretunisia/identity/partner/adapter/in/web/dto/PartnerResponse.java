package tn.exploretunisia.identity.partner.adapter.in.web.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import tn.exploretunisia.identity.partner.domain.PartnerProfile;

import java.time.Instant;
import java.util.UUID;

/**
 * For the partner and for the team.
 *
 * @param code   what the link of the hotel ends with; only once it is accepted
 * @param reason why it was refused or suspended
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record PartnerResponse(UUID id, String name, String contactEmail, String phone, String address, String registrationNumber,
                              PartnerProfile.Status status, String code, String reason, Instant submittedAt, Instant decidedAt, long version) {

    public static PartnerResponse from(PartnerProfile partner) {
        return new PartnerResponse(partner.getId(), partner.getName(), partner.getContactEmail(), partner.getPhone(), partner.getAddress(),
                partner.getRegistrationNumber(), partner.getStatus(), partner.getCode(), partner.getReason(), partner.getSubmittedAt(),
                partner.getDecidedAt(), partner.getVersion());
    }
}
