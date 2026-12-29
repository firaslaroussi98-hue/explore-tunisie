package tn.exploretunisia.identity.partner.application;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import tn.exploretunisia.identity.partner.adapter.out.persistence.PartnerProfileRepository;
import tn.exploretunisia.identity.partner.domain.PartnerProfile;

/** Brings the login server in line with the decisions, like {@code ProviderAccessSync} for providers. */
@Service
public class PartnerAccessSync {

    private static final Logger log = LoggerFactory.getLogger(PartnerAccessSync.class);

    private final PartnerProfileRepository partners;
    private final PartnerAccess access;

    public PartnerAccessSync(PartnerProfileRepository partners, PartnerAccess access) {
        this.partners = partners;
        this.access = access;
    }

    @Scheduled(fixedDelayString = "${etx.keycloak.sync-interval:PT5S}",
            initialDelayString = "${etx.keycloak.sync-interval:PT5S}")
    public void run() {
        for (PartnerProfile partner : partners.findTop50ByAccessPendingTrueOrderByUpdatedAt()) {
            try {
                apply(partner);
            } catch (RuntimeException ex) {
                log.warn("Access of partner {} could not be updated; will retry", partner.getId(), ex);
            }
        }
    }

    private void apply(PartnerProfile partner) {
        if (partner.isActive()) {
            access.grant(partner.getKeycloakUserId(), partner.getId());
        } else {
            access.revoke(partner.getKeycloakUserId());
        }
        if (partners.accessUpdated(partner.getId(), partner.getVersion()) == 0) {
            // The decision changed during the call, and perhaps another instance applied the new one before
            // our call arrived. Doing it once more always ends with the latest decision.
            partners.accessOutdated(partner.getId());
        }
    }
}
