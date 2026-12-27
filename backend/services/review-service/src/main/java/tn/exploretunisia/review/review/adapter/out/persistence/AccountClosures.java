package tn.exploretunisia.review.review.adapter.out.persistence;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.util.UUID;

/** Whose account is closed, as identity-service last said. */
@Repository
public class AccountClosures {

    private final JdbcClient jdbc;

    AccountClosures(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** A review that is written while its account closes waits: either it is ended with the others, or it is refused. */
    public void lock(UUID user) {
        jdbc.sql("SELECT 1 FROM pg_advisory_xact_lock(hashtextextended('account:' || ?::text, 0))").param(user.toString())
                .query(Integer.class).single();
    }

    public boolean isClosed(UUID user) {
        return jdbc.sql("SELECT EXISTS (SELECT 1 FROM account_closure WHERE user_id = ? AND closed)").param(user)
                .query(Boolean.class).single();
    }

    /** @return false when a newer version is already here */
    public boolean save(UUID user, boolean closed, long version) {
        return jdbc.sql("""
                        INSERT INTO account_closure (user_id, closed, version) VALUES (?, ?, ?)
                        ON CONFLICT (user_id) DO UPDATE SET closed = EXCLUDED.closed, version = EXCLUDED.version
                         WHERE account_closure.version < EXCLUDED.version""").params(user, closed, version).update() == 1;
    }
}
