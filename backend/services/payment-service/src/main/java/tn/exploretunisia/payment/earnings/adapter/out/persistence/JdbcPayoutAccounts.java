package tn.exploretunisia.payment.earnings.adapter.out.persistence;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import tn.exploretunisia.payment.earnings.application.port.out.PayoutAccounts;
import tn.exploretunisia.payment.earnings.domain.BankAccount;
import tn.exploretunisia.payment.earnings.domain.Payee;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;

@Repository
class JdbcPayoutAccounts implements PayoutAccounts {

    private final JdbcClient jdbc;
    private final AccountSeal seal;

    JdbcPayoutAccounts(JdbcClient jdbc, AccountSeal seal) {
        this.jdbc = jdbc;
        this.seal = seal;
    }

    /** Two tables of the same form: the constant names of this class, never a text of somebody else. */
    private static String on(Payee payee, String sql) {
        return switch (payee.kind()) {
            case PROVIDER -> sql.replace("{table}", "payout_account").replace("{key}", "provider_id");
            case PARTNER -> sql.replace("{table}", "partner_payout_account").replace("{key}", "partner_id");
        };
    }

    @Override
    public Optional<Summary> summary(Payee payee) {
        return jdbc.sql(on(payee, "SELECT last_digits, version, updated_at FROM {table} WHERE {key} = ?")).param(payee.id())
                .query(JdbcPayoutAccounts::summary).optional();
    }

    private static Summary summary(ResultSet row, int number) throws SQLException {
        return new Summary(row.getString("last_digits"), row.getLong("version"), row.getObject("updated_at", OffsetDateTime.class).toInstant());
    }

    @Override
    public Optional<Opened> open(Payee payee) {
        return jdbc.sql(on(payee, "SELECT sealed, last_digits, version, updated_at FROM {table} WHERE {key} = ?")).param(payee.id())
                .query((row, n) -> {
                    // A name never contains a line break.
                    String[] parts = seal.open(payee.id(), row.getBytes("sealed")).split("\n", 2);
                    return new Opened(new BankAccount(parts[1], parts[0]), summary(row, n));
                }).optional();
    }

    @Override
    public long save(Payee payee, BankAccount account, Instant now) {
        OffsetDateTime at = now.atOffset(ZoneOffset.UTC);
        return jdbc.sql(on(payee, """
                        INSERT INTO {table} ({key}, sealed, last_digits, version, created_at, updated_at) VALUES (?, ?, ?, 1, ?, ?)
                        ON CONFLICT ({key}) DO UPDATE SET sealed = EXCLUDED.sealed, last_digits = EXCLUDED.last_digits,
                               version = {table}.version + 1, updated_at = EXCLUDED.updated_at
                        RETURNING version"""))
                .params(payee.id(), seal.seal(payee.id(), account.iban() + "\n" + account.holder()), account.lastDigits(), at, at)
                .query(Long.class).single();
    }

    @Override
    public void erase(Payee payee) {
        jdbc.sql(on(payee, "DELETE FROM {table} WHERE {key} = ?")).param(payee.id()).update();
    }
}
