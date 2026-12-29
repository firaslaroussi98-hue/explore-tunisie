package tn.exploretunisia.identity.account.adapter.in.web.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import tn.exploretunisia.identity.account.application.AccountService.Found;
import tn.exploretunisia.identity.account.application.Accounts.Account;
import tn.exploretunisia.identity.partner.domain.PartnerProfile;
import tn.exploretunisia.identity.provider.domain.ProviderProfile;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * @param closed   by the person: only the archive opens it again
 * @param changing the login server applies the last decision within seconds
 * @param staff    then it cannot be blocked here
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record AccountResponse(UUID id, String email, boolean emailVerified, Instant createdAt, List<String> roles, boolean staff,
                              boolean blocked, boolean closed, boolean changing, Provider provider, Hotel partner) {

    /** @param status of the provider: blocking the person does not suspend it */
    public record Provider(UUID id, String businessName, String status) {

        static Provider of(ProviderProfile profile) {
            return new Provider(profile.getId(), profile.getBusinessName(), profile.getStatus().name());
        }
    }

    /** @param status of the partner: blocking the person does not suspend it, its link still works */
    public record Hotel(UUID id, String name, String status) {

        static Hotel of(PartnerProfile profile) {
            return new Hotel(profile.getId(), profile.getName(), profile.getStatus().name());
        }
    }

    public static AccountResponse from(Found found) {
        Account account = found.account();
        return new AccountResponse(account.id(), account.email(), account.emailVerified(), account.createdAt(),
                account.roles().stream().filter(role -> !role.equals("STAFF")).sorted().toList(), account.isStaff(),
                found.blocked(), found.closed(), found.changing(), found.provider().map(Provider::of).orElse(null),
                found.partner().map(Hotel::of).orElse(null));
    }
}
