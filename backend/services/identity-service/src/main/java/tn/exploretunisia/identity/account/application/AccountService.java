package tn.exploretunisia.identity.account.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionOperations;
import tn.exploretunisia.commons.audit.AuditRecorder;
import tn.exploretunisia.commons.error.ResourceNotFoundException;
import tn.exploretunisia.commons.security.CurrentPrincipal;
import tn.exploretunisia.identity.account.adapter.out.persistence.AccountBlocks;
import tn.exploretunisia.identity.account.application.Accounts.Account;
import tn.exploretunisia.identity.account.domain.AccountDomainException;
import tn.exploretunisia.identity.provider.adapter.out.persistence.ProviderProfileRepository;
import tn.exploretunisia.identity.provider.domain.ProviderProfile;

import java.util.Optional;
import java.util.UUID;

/**
 * Administrators find one account and may block it. They cannot browse accounts, give roles or touch the staff: that needs
 * the login server itself. The login server is never called inside a transaction.
 */
@Service
public class AccountService {

    /** @param changing a decision that the login server does not know yet */
    public record Found(Account account, boolean blocked, boolean changing, Optional<ProviderProfile> provider) {
    }

    private static final String TARGET = "User";

    private final Accounts accounts;
    private final AccountBlocks blocks;
    private final ProviderProfileRepository providers;
    private final AuditRecorder audit;
    private final CurrentPrincipal currentPrincipal;
    private final TransactionOperations transaction;

    public AccountService(Accounts accounts, AccountBlocks blocks, ProviderProfileRepository providers, AuditRecorder audit,
                          CurrentPrincipal currentPrincipal, TransactionOperations transaction) {
        this.accounts = accounts;
        this.blocks = blocks;
        this.providers = providers;
        this.audit = audit;
        this.currentPrincipal = currentPrincipal;
        this.transaction = transaction;
    }

    public Found get(UUID id) {
        // Read first: a decision that is applied meanwhile is then still shown as waiting, and the page asks again.
        Optional<AccountBlocks.Block> waiting = blocks.find(id).filter(AccountBlocks.Block::pending);
        Account account = accounts.find(id).orElseThrow(() -> new ResourceNotFoundException(TARGET, id));
        return new Found(account, waiting.map(AccountBlocks.Block::blocked).orElse(!account.enabled()), waiting.isPresent(),
                providers.findByUserProfileKeycloakUserId(id));
    }

    /** The address is not repeated in the error: errors are logged. */
    public UUID findByEmail(String email) {
        return accounts.findByEmail(email).orElseThrow(() -> new ResourceNotFoundException(TARGET, "with this address"));
    }

    public Found block(UUID id, String reason) {
        return decide(id, true, reason);
    }

    public Found unblock(UUID id, String reason) {
        return decide(id, false, reason);
    }

    private Found decide(UUID id, boolean blocked, String reason) {
        Found found = get(id);
        if (found.account().isStaff() || id.equals(currentPrincipal.userId())) {
            throw AccountDomainException.staff();
        }
        if (found.blocked() == blocked) {
            throw AccountDomainException.unchanged();
        }
        transaction.executeWithoutResult(status -> {
            blocks.decide(id, blocked);
            audit.record(blocked ? "USER_BLOCKED" : "USER_UNBLOCKED", TARGET, id, reason);
        });
        return new Found(found.account(), blocked, true, found.provider());
    }
}
