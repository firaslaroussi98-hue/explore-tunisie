package tn.exploretunisia.identity.user.application;

import java.util.Optional;
import java.util.UUID;

/** Which address somebody has in the login server now. A profile only follows it when its owner visits. */
public interface LoginAddresses {

    /** @return empty when the account is gone or its address is not verified */
    Optional<String> verifiedAddressOf(UUID keycloakUserId);
}
