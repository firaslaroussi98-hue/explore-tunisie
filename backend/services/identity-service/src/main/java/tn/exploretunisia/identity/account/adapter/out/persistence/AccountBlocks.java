package tn.exploretunisia.identity.account.adapter.out.persistence;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Who may not sign in: blocked by an administrator, or closed by the person. */
@Repository
public class AccountBlocks {

    /** @param pending the login server does not know it yet */
    public record Block(UUID userId, boolean blocked, boolean closed, boolean pending, long version) {

        public boolean mayEnter() {
            return !blocked && !closed;
        }
    }

    private final JdbcClient jdbc;

    public AccountBlocks(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<Block> find(UUID userId) {
        return jdbc.sql("SELECT user_id, blocked, closed, pending, version FROM account_block WHERE user_id = ?").param(userId)
                .query(Block.class).optional();
    }

    public void block(UUID userId, boolean blocked) {
        set("blocked", userId, blocked);
    }

    public void close(UUID userId, boolean closed) {
        set("closed", userId, closed);
    }

    private void set(String column, UUID userId, boolean value) {
        jdbc.sql("""
                        INSERT INTO account_block (user_id, %1$s) VALUES (?, ?)
                        ON CONFLICT (user_id) DO UPDATE SET %1$s = EXCLUDED.%1$s, pending = true,
                               version = account_block.version + 1, decided_at = now()""".formatted(column))
                .params(userId, value).update();
    }

    /** The login no longer exists. */
    public void gone(UUID userId) {
        jdbc.sql("UPDATE account_block SET pending = false WHERE user_id = ?").param(userId).update();
    }

    public List<Block> pending() {
        return jdbc.sql("SELECT user_id, blocked, closed, pending, version FROM account_block WHERE pending ORDER BY decided_at LIMIT 50")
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
