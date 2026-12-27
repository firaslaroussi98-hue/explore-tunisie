package tn.exploretunisia.identity.account.adapter.out.keycloak;

import org.springframework.stereotype.Component;
import tn.exploretunisia.identity.account.application.Accounts;
import tn.exploretunisia.identity.user.application.LoginAddresses;

import java.util.Optional;
import java.util.UUID;

@Component
class KeycloakAddresses implements LoginAddresses {

    private final Accounts accounts;

    KeycloakAddresses(Accounts accounts) {
        this.accounts = accounts;
    }

    @Override
    public Optional<String> verifiedAddressOf(UUID keycloakUserId) {
        return accounts.find(keycloakUserId).filter(Accounts.Account::emailVerified).map(Accounts.Account::email);
    }
}
