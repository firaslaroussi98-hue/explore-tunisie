package tn.exploretunisia.identity.account.application;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import tn.exploretunisia.identity.account.adapter.out.persistence.AccountBlocks;

import java.util.UUID;

/** Brings the login server in line with the decisions. They are saved first, so none is lost when Keycloak is down. */
@Service
public class AccountBlockSync {

    private static final Logger log = LoggerFactory.getLogger(AccountBlockSync.class);

    private final AccountBlocks blocks;
    private final Accounts accounts;

    public AccountBlockSync(AccountBlocks blocks, Accounts accounts) {
        this.blocks = blocks;
        this.accounts = accounts;
    }

    @Scheduled(fixedDelayString = "${etx.keycloak.sync-interval:PT5S}",
            initialDelayString = "${etx.keycloak.sync-interval:PT5S}")
    public void run() {
        blocks.pending().forEach(this::apply);
    }

    /** At once, for somebody who waits for it. When it fails, the next round tries again. Never inside a transaction. */
    void apply(UUID userId) {
        blocks.pending().stream().filter(block -> block.userId().equals(userId)).forEach(this::apply);
    }

    private void apply(AccountBlocks.Block block) {
        try {
            if (!block.mayEnter() && accounts.find(block.userId()).filter(Accounts.Account::isStaff).isPresent()) {
                log.error("Account {} joined the staff after it was blocked or closed, and stays open; decide in Keycloak", block.userId());
            } else {
                accounts.setEnabled(block.userId(), block.mayEnter());
            }
            blocks.applied(block);
        } catch (RuntimeException ex) {
            log.warn("Account {} could not be {}; will retry", block.userId(), block.mayEnter() ? "opened" : "shut", ex);
        }
    }
}
