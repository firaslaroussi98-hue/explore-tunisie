package tn.exploretunisia.identity.provider.application;

import java.util.UUID;

/** What the login server lets a person do. Both calls may be repeated without harm. */
public interface ProviderAccess {

    void grant(UUID keycloakUserId, UUID providerId);

    /** Also ends the open sessions of the person. */
    void revoke(UUID keycloakUserId);
}
