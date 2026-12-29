package tn.exploretunisia.identity.partner.adapter.out.keycloak;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Component;
import tn.exploretunisia.identity.provider.adapter.out.keycloak.KeycloakProperties;
import tn.exploretunisia.identity.partner.application.PartnerAccess;
import tn.exploretunisia.identity.shared.keycloak.KeycloakRole;

import java.util.UUID;

@Component
@EnableConfigurationProperties(KeycloakProperties.class)
class KeycloakPartnerAccess implements PartnerAccess {

    private final KeycloakRole role;

    KeycloakPartnerAccess(KeycloakProperties properties) {
        this.role = new KeycloakRole(properties, "PARTNER", "partner_id");
    }

    @Override
    public void grant(UUID user, UUID partnerId) {
        role.grant(user, partnerId);
    }

    @Override
    public void revoke(UUID user) {
        role.revoke(user);
    }
}
