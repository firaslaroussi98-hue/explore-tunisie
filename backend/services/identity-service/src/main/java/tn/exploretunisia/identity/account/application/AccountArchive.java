package tn.exploretunisia.identity.account.application;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.exploretunisia.commons.audit.AuditRecorder;
import tn.exploretunisia.commons.error.ResourceNotFoundException;
import tn.exploretunisia.commons.history.ArchivePeriod;
import tn.exploretunisia.identity.account.adapter.out.persistence.AccountBlocks;
import tn.exploretunisia.identity.partner.adapter.out.persistence.PartnerProfileRepository;
import tn.exploretunisia.identity.partner.application.PartnerEvents;
import tn.exploretunisia.identity.partner.domain.PartnerProfile;
import tn.exploretunisia.identity.provider.adapter.out.persistence.ProviderProfileRepository;
import tn.exploretunisia.identity.provider.application.ProviderEvents;
import tn.exploretunisia.identity.provider.domain.ProviderProfile;
import tn.exploretunisia.identity.user.adapter.out.persistence.UserProfileRepository;
import tn.exploretunisia.identity.user.domain.UserProfile;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

/** Closed accounts, for the super administrator only. */
@Service
public class AccountArchive {

    /** @param restorableUntil empty once it is erased */
    public record Archived(UserProfile user, Instant restorableUntil) {
    }

    private static final String TARGET = "User";

    private final UserProfileRepository profiles;
    private final ProviderProfileRepository providers;
    private final ProviderEvents providerEvents;
    private final PartnerProfileRepository partners;
    private final PartnerEvents partnerEvents;
    private final AccountBlocks blocks;
    private final AccountEvents events;
    private final AuditRecorder audit;
    private final Clock clock;
    private final ArchivePeriod archive;

    AccountArchive(UserProfileRepository profiles, ProviderProfileRepository providers, ProviderEvents providerEvents, PartnerProfileRepository partners,
                   PartnerEvents partnerEvents, AccountBlocks blocks, AccountEvents events, AuditRecorder audit, Clock clock,
                   ArchivePeriod archive) {
        this.profiles = profiles;
        this.providers = providers;
        this.providerEvents = providerEvents;
        this.partners = partners;
        this.partnerEvents = partnerEvents;
        this.blocks = blocks;
        this.events = events;
        this.audit = audit;
        this.clock = clock;
        this.archive = archive;
    }

    @Transactional(readOnly = true)
    public Page<Archived> list(Pageable pageable) {
        return profiles.findByValidToNotNullOrderByValidToDescId(pageable).map(this::view);
    }

    /** The address is not repeated in the error: errors are logged. */
    @Transactional(readOnly = true)
    public Archived find(String email) {
        return profiles.findByEmailAndValidToNotNull(email.toLowerCase()).map(this::view)
                .orElseThrow(() -> new ResourceNotFoundException(TARGET, "with this address"));
    }

    /** The login opens a moment later, see {@link AccountBlockSync}, unless an administrator had blocked it. */
    @Transactional
    public void restore(UUID id, String reason) {
        UserProfile user = profiles.lock(id).orElseThrow(() -> new ResourceNotFoundException(TARGET, id));
        Instant now = Instant.now(clock);
        user.restore(now);
        providers.findByUserProfileKeycloakUserId(id).filter(provider -> provider.getStatus() == ProviderProfile.Status.CLOSED)
                .ifPresent(provider -> {
                    provider.reopen(now);
                    providerEvents.publish("provider.reopened.v1", provider);
                });
        partners.findByUserProfileKeycloakUserId(id).filter(partner -> partner.getStatus() == PartnerProfile.Status.CLOSED)
                .ifPresent(partner -> {
                    partner.reopen(now);
                    partnerEvents.publish("partner.reopened.v1", partner);
                });
        blocks.close(id, false);
        audit.record("ACCOUNT_RESTORED", TARGET, id, reason);
        events.publish(AccountEvents.RESTORED, user);
    }

    private Archived view(UserProfile user) {
        return new Archived(user, user.getErasedAt() == null ? archive.until(user.getValidTo()) : null);
    }
}
