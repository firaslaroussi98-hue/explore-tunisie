package tn.exploretunisia.payment.earnings.adapter.out.persistence;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import tn.exploretunisia.payment.earnings.application.port.out.PayoutAccounts;
import tn.exploretunisia.payment.earnings.domain.BankAccount;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

@Repository
class JdbcPayoutAccounts implements PayoutAccounts {

    private final JdbcClient jdbc;
    private final AccountSeal seal;

    JdbcPayoutAccounts(JdbcClient jdbc, AccountSeal seal) {
        this.jdbc = jdbc;
        this.seal = seal;
    }

    @Override
    public Optional<Summary> summary(UUID provider) {
        return jdbc.sql("SELECT last_digits, version, updated_at FROM payout_account WHERE provider_id = ?").param(provider)
                .query(JdbcPayoutAccounts::summary).optional();
    }

    private static Summary summary(ResultSet row, int number) throws SQLException {
        return new Summary(row.getString("last_digits"), row.getLong("version"), row.getObject("updated_at", OffsetDateTime.class).toInstant());
    }

    @Override
    public Optional<Opened> open(UUID provider) {
        return jdbc.sql("SELECT sealed, last_digits, version, updated_at FROM payout_account WHERE provider_id = ?").param(provider)
                .query((row, n) -> {
                    // A name never contains a line break.
                    String[] parts = seal.open(provider, row.getBytes("sealed")).split("\n", 2);
                    return new Opened(new BankAccount(parts[1], parts[0]), summary(row, n));
                }).optional();
    }

    @Override
    public long save(UUID provider, BankAccount account, Instant now) {
        OffsetDateTime at = now.atOffset(ZoneOffset.UTC);
        return jdbc.sql("""
                        INSERT INTO payout_account (provider_id, sealed, last_digits, version, created_at, updated_at) VALUES (?, ?, ?, 1, ?, ?)
                        ON CONFLICT (provider_id) DO UPDATE SET sealed = EXCLUDED.sealed, last_digits = EXCLUDED.last_digits,
                               version = payout_account.version + 1, updated_at = EXCLUDED.updated_at
                        RETURNING version""")
                .params(provider, seal.seal(provider, account.iban() + "\n" + account.holder()), account.lastDigits(), at, at)
                .query(Long.class).single();
    }

    @Override
    public void erase(UUID provider) {
        jdbc.sql("DELETE FROM payout_account WHERE provider_id = ?").param(provider).update();
    }
}
