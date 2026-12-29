package tn.exploretunisia.identity.partner.application;

import java.util.UUID;

/** What the login server lets a partner do. Both calls may be repeated without harm. */
public interface PartnerAccess {

    void grant(UUID keycloakUserId, UUID partnerId);

    /** Also ends the open sessions of the person. */
    void revoke(UUID keycloakUserId);
}
