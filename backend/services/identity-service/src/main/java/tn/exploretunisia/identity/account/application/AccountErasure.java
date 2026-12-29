package tn.exploretunisia.identity.account.application;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Limit;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionOperations;
import tn.exploretunisia.commons.history.ArchivePeriod;
import tn.exploretunisia.identity.account.adapter.out.persistence.AccountBlocks;
import tn.exploretunisia.identity.partner.adapter.out.persistence.PartnerProfileRepository;
import tn.exploretunisia.identity.partner.application.PartnerEvents;
import tn.exploretunisia.identity.provider.adapter.out.persistence.ProviderApplicationRepository;
import tn.exploretunisia.identity.provider.adapter.out.persistence.ProviderProfileRepository;
import tn.exploretunisia.identity.provider.application.ProviderDocumentService;
import tn.exploretunisia.identity.provider.application.ProviderEvents;
import tn.exploretunisia.identity.user.adapter.out.persistence.UserProfileRepository;
import tn.exploretunisia.identity.user.domain.UserProfile;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

/**
 * Erases the personal details of accounts that were closed long enough ago. The files and the login go first, outside any
 * transaction; when one of them fails, the next run does it all again.
 */
@Service
public class AccountErasure {

    private static final Logger log = LoggerFactory.getLogger(AccountErasure.class);
    private static final Limit BATCH = Limit.of(50);

    private final UserProfileRepository profiles;
    private final ProviderProfileRepository providers;
    private final ProviderApplicationRepository applications;
    private final ProviderDocumentService documents;
    private final Accounts accounts;
    private final AccountBlocks blocks;
    private final AccountEvents events;
    private final ProviderEvents providerEvents;
    private final PartnerProfileRepository partners;
    private final PartnerEvents partnerEvents;
    private final Obligations obligations;
    private final TransactionOperations transaction;
    private final Clock clock;
    private final ArchivePeriod archive;

    AccountErasure(UserProfileRepository profiles, ProviderProfileRepository providers, ProviderApplicationRepository applications,
                   ProviderDocumentService documents, Accounts accounts, AccountBlocks blocks, AccountEvents events, ProviderEvents providerEvents,
                   PartnerProfileRepository partners, PartnerEvents partnerEvents, Obligations obligations,
                   TransactionOperations transaction, Clock clock, ArchivePeriod archive) {
        this.profiles = profiles;
        this.providers = providers;
        this.applications = applications;
        this.documents = documents;
        this.accounts = accounts;
        this.blocks = blocks;
        this.events = events;
        this.providerEvents = providerEvents;
        this.partners = partners;
        this.partnerEvents = partnerEvents;
        this.obligations = obligations;
        this.transaction = transaction;
        this.clock = clock;
        this.archive = archive;
    }

    @Scheduled(fixedDelayString = "${etx.archive.erase-interval:PT1H}", initialDelayString = "${etx.archive.erase-interval:PT1H}")
    public void run() {
        for (UUID id : profiles.toErase(archive.endedBefore(Instant.now(clock)), BATCH)) {
            try {
                erase(id);
            } catch (RuntimeException ex) {
                // Only its class: the message could contain a detail of the person.
                log.error("Account {} could not be erased, the next run tries again: {}", id, ex.getClass().getName());
            }
        }
    }

    /** An error when payment-service does not answer: then nothing is erased in this run. */
    private boolean moneyIsDue(UUID id) {
        return providers.findByUserProfileKeycloakUserId(id).filter(provider -> obligations.account(provider.getId()).balance() != 0).isPresent()
                || partners.findByUserProfileKeycloakUserId(id).filter(partner -> obligations.partnerAccount(partner.getId()).balance() != 0).isPresent();
    }

    private void erase(UUID id) {
        if (accounts.find(id).filter(Accounts.Account::isStaff).isPresent()) {
            log.error("Account {} joined the staff after it was closed and is not erased; decide in Keycloak", id);
            return;
        }
        if (moneyIsDue(id)) {
            // A transfer that came back after the account was closed. Without the name and the bank details nobody could pay it.
            log.error("Account {} is not erased: money is still due. Finance has to settle it first", id);
            return;
        }
        boolean started = Boolean.TRUE.equals(transaction.execute(status -> {
            UserProfile user = profiles.lock(id).orElseThrow();
            // It may have been restored since the list was read.
            if (!user.isClosed() || user.getValidTo().isAfter(archive.endedBefore(Instant.now(clock)))) {
                return false;
            }
            user.startErasure(Instant.now(clock));
            return true;
        }));
        if (!started) {
            return;
        }
        documents.removeAllOf(id);
        accounts.delete(id);
        transaction.executeWithoutResult(status -> {
            UserProfile user = profiles.lock(id).orElseThrow();
            if (user.getErasedAt() != null) {
                return; // another instance was faster
            }
            Instant now = Instant.now(clock);
            user.erase(now);
            providers.findByUserProfileKeycloakUserId(id).ifPresent(provider -> {
                provider.erase(now);
                applications.eraseReasons(provider.getId());
                providerEvents.erased(provider);
            });
            partners.findByUserProfileKeycloakUserId(id).ifPresent(partner -> {
                partner.erase(now);
                partnerEvents.erased(partner);
            });
            blocks.gone(id);
            events.publish(AccountEvents.ERASED, user);
        });
        log.info("Account {} was erased", id);
    }
}
