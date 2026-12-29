package tn.exploretunisia.identity.provider.application;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Limit;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionOperations;
import tn.exploretunisia.identity.provider.adapter.out.persistence.ProviderApplicationRepository;
import tn.exploretunisia.identity.provider.adapter.out.persistence.ProviderProfileRepository;
import tn.exploretunisia.identity.provider.domain.ProviderApplication;
import tn.exploretunisia.identity.provider.domain.ProviderProfile;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

/**
 * An application that was never sent keeps copies of identity papers that nobody needs. After 60 days without a change the
 * person is reminded, after 90 the documents are deleted, and never less than 30 days after the reminder.
 */
@Service
public class ForgottenDrafts {

    static final Duration REMIND_AFTER = Duration.ofDays(60);
    static final Duration NOTICE = Duration.ofDays(30);

    private static final Logger log = LoggerFactory.getLogger(ForgottenDrafts.class);
    private static final Limit BATCH = Limit.of(100);

    private final ProviderApplicationRepository applications;
    private final ProviderProfileRepository providers;
    private final ProviderDocumentService documents;
    private final ProviderEvents events;
    private final TransactionOperations transaction;
    private final Clock clock;

    ForgottenDrafts(ProviderApplicationRepository applications, ProviderProfileRepository providers, ProviderDocumentService documents,
                    ProviderEvents events, TransactionOperations transaction, Clock clock) {
        this.applications = applications;
        this.providers = providers;
        this.documents = documents;
        this.events = events;
        this.transaction = transaction;
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "PT1H", initialDelayString = "PT2M")
    public void run() {
        Instant now = Instant.now(clock);
        for (UUID application : applications.draftsToRemind(now.minus(REMIND_AFTER), BATCH)) {
            quietly(application, () -> remind(application, now));
        }
        for (UUID application : applications.draftsToEmpty(now.minus(REMIND_AFTER).minus(NOTICE), now.minus(NOTICE), BATCH)) {
            quietly(application, () -> documents.removeOfDraft(application, now.minus(REMIND_AFTER).minus(NOTICE)));
        }
    }

    private void remind(UUID id, Instant now) {
        transaction.executeWithoutResult(status -> applications.lock(id)
                // Changed or sent since the list was read.
                .filter(application -> application.isUntouchedSince(now.minus(REMIND_AFTER)))
                .ifPresent(application -> {
                    application.reminded(now);
                    ProviderProfile provider = providers.findById(application.getProviderId()).orElseThrow();
                    provider.touch(now);
                    events.draftForgotten(provider, application.getPurpose() == ProviderApplication.Purpose.STAYS, now.plus(NOTICE));
                }));
    }

    private static void quietly(UUID application, Runnable work) {
        try {
            work.run();
        } catch (RuntimeException ex) {
            log.error("The forgotten draft {} is tried again in an hour", application, ex);
        }
    }
}
