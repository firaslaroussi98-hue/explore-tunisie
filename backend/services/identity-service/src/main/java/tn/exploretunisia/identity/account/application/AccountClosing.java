package tn.exploretunisia.identity.account.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionOperations;
import tn.exploretunisia.commons.audit.AuditRecorder;
import tn.exploretunisia.commons.error.ResourceNotFoundException;
import tn.exploretunisia.commons.history.ArchivePeriod;
import tn.exploretunisia.commons.security.CurrentPrincipal;
import tn.exploretunisia.identity.account.adapter.out.persistence.AccountBlocks;
import tn.exploretunisia.identity.account.domain.AccountDomainException;
import tn.exploretunisia.identity.provider.adapter.out.persistence.ProviderApplicationRepository;
import tn.exploretunisia.identity.provider.adapter.out.persistence.ProviderProfileRepository;
import tn.exploretunisia.identity.provider.domain.ProviderApplication;
import tn.exploretunisia.identity.provider.domain.ProviderProfile;
import tn.exploretunisia.identity.user.adapter.out.persistence.UserProfileRepository;
import tn.exploretunisia.identity.user.application.UserService;
import tn.exploretunisia.identity.user.domain.UserProfile;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;

/**
 * A traveler closes the account. Nothing is deleted: it ends, leaves the site and goes to the archive, where a super
 * administrator can restore it until {@link AccountErasure} removes the personal details.
 */
@Service
public class AccountClosing {

    /** Why it cannot be closed now. */
    public enum Obstacle {
        /** Ends in the login server only. */
        STAFF,
        /** Has activities, dates and money: that needs a conversation. */
        PROVIDER,
        APPLICATION,
        UPCOMING_BOOKING,
        WAITING_FOR_PAYMENT,
        OPEN_REFUND
    }

    /**
     * @param restorableUntil when it would be erased if it were closed now
     */
    public record Outlook(Set<Obstacle> obstacles, boolean freshLogin, Instant restorableUntil) {
    }

    private static final Duration FRESH = Duration.ofMinutes(5);

    private final UserService users;
    private final UserProfileRepository profiles;
    private final ProviderProfileRepository providers;
    private final ProviderApplicationRepository applications;
    private final Accounts accounts;
    private final AccountBlocks blocks;
    private final Obligations obligations;
    private final AccountBlockSync login;
    private final AccountEvents events;
    private final AuditRecorder audit;
    private final CurrentPrincipal currentPrincipal;
    private final TransactionOperations transaction;
    private final Clock clock;
    private final ArchivePeriod archive;

    AccountClosing(UserService users, UserProfileRepository profiles, ProviderProfileRepository providers,
                   ProviderApplicationRepository applications, Accounts accounts, AccountBlocks blocks, AccountBlockSync login, Obligations obligations,
                   AccountEvents events, AuditRecorder audit, CurrentPrincipal currentPrincipal, TransactionOperations transaction,
                   Clock clock, ArchivePeriod archive) {
        this.users = users;
        this.profiles = profiles;
        this.providers = providers;
        this.applications = applications;
        this.accounts = accounts;
        this.blocks = blocks;
        this.login = login;
        this.obligations = obligations;
        this.events = events;
        this.audit = audit;
        this.currentPrincipal = currentPrincipal;
        this.transaction = transaction;
        this.clock = clock;
        this.archive = archive;
    }

    public Outlook look() {
        UUID id = currentPrincipal.userId();
        Set<Obstacle> obstacles = own(id);
        add(obstacles, obligations.payments(id));
        add(obstacles, obligations.bookings(id));
        return new Outlook(obstacles, isFresh(), archive.until(Instant.now(clock)));
    }

    /**
     * The services are asked before the transaction. The last question also stops new bookings, so it is asked
     * only when nothing else is in the way.
     *
     * @return until when it can be restored
     */
    public Instant close(String language) {
        if (!isFresh()) {
            throw AccountDomainException.loginAgain();
        }
        UUID id = currentPrincipal.userId();
        // Somebody who never opened a page of the account has no profile yet. A closed one is refused here.
        users.registerCurrentUser(null, null, null);
        Set<Obstacle> obstacles = own(id);
        add(obstacles, obligations.payments(id));
        add(obstacles, obligations.bookings(id));
        if (obstacles.isEmpty()) {
            add(obstacles, obligations.stopBooking(id));
        }
        refuse(obstacles);
        Instant restorableUntil = transaction.execute(status -> {
            UserProfile user = profiles.lock(id).orElseThrow();
            // An application that was sent meanwhile held the same lock.
            refuse(ofProvider(id));
            Instant now = Instant.now(clock);
            user.close(now);
            blocks.close(id, true);
            audit.record("ACCOUNT_CLOSED", "User", id, null);
            Instant until = archive.until(now);
            events.closed(user, language, until);
            return until;
        });
        login.apply(id);
        return restorableUntil;
    }

    private boolean isFresh() {
        return currentPrincipal.signedInAt().filter(login -> login.isAfter(Instant.now(clock).minus(FRESH))).isPresent();
    }

    private static void refuse(Set<Obstacle> obstacles) {
        if (!obstacles.isEmpty()) {
            throw AccountDomainException.inUse(obstacles.stream().map(Obstacle::name).toList());
        }
    }

    private Set<Obstacle> own(UUID id) {
        Set<Obstacle> obstacles = ofProvider(id);
        if (accounts.find(id).orElseThrow(() -> new ResourceNotFoundException("User", id)).isStaff()) {
            obstacles.add(Obstacle.STAFF);
        }
        return obstacles;
    }

    private Set<Obstacle> ofProvider(UUID id) {
        Set<Obstacle> obstacles = EnumSet.noneOf(Obstacle.class);
        providers.findByUserProfileKeycloakUserId(id).ifPresent(provider -> {
            if (provider.getStatus() != ProviderProfile.Status.APPLICANT) {
                obstacles.add(Obstacle.PROVIDER);
            } else if (applications.findFirstByProviderIdOrderByCreatedAtDesc(provider.getId()).map(ProviderApplication::getStatus)
                    .filter(state -> state != ProviderApplication.Status.DRAFT && state != ProviderApplication.Status.REJECTED).isPresent()) {
                obstacles.add(Obstacle.APPLICATION);
            }
        });
        return obstacles;
    }

    private static void add(Set<Obstacle> obstacles, Obligations.Payments open) {
        if (open.openPayments() > 0) {
            obstacles.add(Obstacle.WAITING_FOR_PAYMENT);
        }
        if (open.openRefunds() > 0) {
            obstacles.add(Obstacle.OPEN_REFUND);
        }
    }

    private static void add(Set<Obstacle> obstacles, Obligations.Bookings open) {
        if (open.upcomingBookings() > 0) {
            obstacles.add(Obstacle.UPCOMING_BOOKING);
        }
        if (open.waitingForPayment() > 0) {
            obstacles.add(Obstacle.WAITING_FOR_PAYMENT);
        }
        if (open.refundsStarting() > 0) {
            obstacles.add(Obstacle.OPEN_REFUND);
        }
    }
}
