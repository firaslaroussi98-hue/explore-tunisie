package tn.exploretunisia.identity.provider.application;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import tn.exploretunisia.identity.provider.adapter.out.persistence.ProviderProfileRepository;
import tn.exploretunisia.identity.provider.domain.ProviderProfile;

/**
 * Brings the login server in line with the decisions. Decisions are saved first and applied here, so
 * they are never lost when Keycloak is down.
 */
@Service
public class ProviderAccessSync {

    private static final Logger log = LoggerFactory.getLogger(ProviderAccessSync.class);

    private final ProviderProfileRepository providers;
    private final ProviderAccess access;

    public ProviderAccessSync(ProviderProfileRepository providers, ProviderAccess access) {
        this.providers = providers;
        this.access = access;
    }

    @Scheduled(fixedDelayString = "${etx.keycloak.sync-interval:PT5S}",
            initialDelayString = "${etx.keycloak.sync-interval:PT5S}")
    public void run() {
        for (ProviderProfile provider : providers.findTop50ByAccessPendingTrueOrderByUpdatedAt()) {
            try {
                apply(provider);
            } catch (RuntimeException ex) {
                log.warn("Access of provider {} could not be updated; will retry", provider.getId(), ex);
            }
        }
    }

    private void apply(ProviderProfile provider) {
        if (provider.isActive()) {
            access.grant(provider.getKeycloakUserId(), provider.getId());
        } else {
            access.revoke(provider.getKeycloakUserId());
        }
        if (providers.accessUpdated(provider.getId(), provider.getVersion()) == 0) {
            // The decision changed during the call, and perhaps another instance applied the new one before
            // our call arrived. Doing it once more always ends with the latest decision.
            providers.accessOutdated(provider.getId());
        }
    }
}
