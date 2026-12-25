package tn.exploretunisia.identity.provider.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.exploretunisia.commons.error.ResourceNotFoundException;
import tn.exploretunisia.commons.security.CurrentPrincipal;
import tn.exploretunisia.identity.provider.adapter.out.persistence.ProviderProfileRepository;
import tn.exploretunisia.identity.provider.domain.ProviderProfile;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

@Service
@Transactional
public class ProviderService {

    private final ProviderProfileRepository providers;
    private final CurrentPrincipal currentPrincipal;
    private final ProviderEvents events;
    private final Clock clock;

    public ProviderService(ProviderProfileRepository providers, CurrentPrincipal currentPrincipal,
                           ProviderEvents events, Clock clock) {
        this.providers = providers;
        this.currentPrincipal = currentPrincipal;
        this.events = events;
        this.clock = clock;
    }

    /** An applicant or a suspended provider has no public page. */
    @Transactional(readOnly = true)
    public ProviderProfile getPublic(UUID id) {
        return providers.findById(id).filter(ProviderProfile::isActive)
                .orElseThrow(() -> new ResourceNotFoundException("Provider", id));
    }

    @Transactional(readOnly = true)
    public ProviderProfile getCurrentProvider() {
        UUID user = currentPrincipal.userId();
        return providers.findByUserProfileKeycloakUserId(user).filter(ProviderProfile::isActive)
                .orElseThrow(() -> new ResourceNotFoundException("Provider", user));
    }

    public ProviderProfile updateCurrentProvider(String businessName, String contactEmail,
                                                 String phone, String address, String description) {
        ProviderProfile profile = getCurrentProvider();
        profile.updateProfile(businessName, contactEmail, phone, address, description, Instant.now(clock));
        events.publish("provider.updated.v1", profile);
        return profile;
    }
}
