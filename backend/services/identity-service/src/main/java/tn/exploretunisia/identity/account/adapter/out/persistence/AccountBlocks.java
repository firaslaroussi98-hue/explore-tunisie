package tn.exploretunisia.identity.account.adapter.out.persistence;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** What administrators decided about accounts. */
@Repository
public class AccountBlocks {

    /** @param pending the login server does not know it yet */
    public record Block(UUID userId, boolean blocked, boolean pending, long version) {
    }

    private final JdbcClient jdbc;

    public AccountBlocks(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<Block> find(UUID userId) {
        return jdbc.sql("SELECT user_id, blocked, pending, version FROM account_block WHERE user_id = ?").param(userId)
                .query(Block.class).optional();
    }

    public void decide(UUID userId, boolean blocked) {
        jdbc.sql("""
                        INSERT INTO account_block (user_id, blocked) VALUES (?, ?)
                        ON CONFLICT (user_id) DO UPDATE SET blocked = EXCLUDED.blocked, pending = true,
                               version = account_block.version + 1, decided_at = now()""")
                .params(userId, blocked).update();
    }

    public List<Block> pending() {
        return jdbc.sql("SELECT user_id, blocked, pending, version FROM account_block WHERE pending ORDER BY decided_at LIMIT 50")
                .query(Block.class).list();
    }

    /**
     * When the decision changed during the call, another instance may have applied the new one before our call arrived.
     * Doing it once more always ends with the latest decision.
     */
    public void applied(Block block) {
        jdbc.sql("UPDATE account_block SET pending = (version <> ?) WHERE user_id = ?").params(block.version(), block.userId())
                .update();
    }
}
