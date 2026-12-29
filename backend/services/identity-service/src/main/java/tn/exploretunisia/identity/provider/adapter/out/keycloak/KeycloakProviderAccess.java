package tn.exploretunisia.identity.provider.adapter.out.keycloak;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Component;
import tn.exploretunisia.identity.provider.application.ProviderAccess;
import tn.exploretunisia.identity.shared.keycloak.KeycloakRole;

import java.util.UUID;

@Component
@EnableConfigurationProperties(KeycloakProperties.class)
class KeycloakProviderAccess implements ProviderAccess {

    private final KeycloakRole role;

    KeycloakProviderAccess(KeycloakProperties properties) {
        this.role = new KeycloakRole(properties, "PROVIDER", "provider_id");
    }

    @Override
    public void grant(UUID user, UUID providerId) {
        role.grant(user, providerId);
    }

    @Override
    public void revoke(UUID user) {
        role.revoke(user);
    }
}
