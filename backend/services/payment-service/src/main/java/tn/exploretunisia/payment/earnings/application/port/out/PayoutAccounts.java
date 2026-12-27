package tn.exploretunisia.payment.earnings.application.port.out;

import tn.exploretunisia.payment.earnings.domain.BankAccount;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/** Bank details, encrypted before they are stored. */
public interface PayoutAccounts {

    /** What may be shown without opening it. */
    record Summary(String lastDigits, long version, Instant changedAt) {
    }

    /** Both of the same moment: finance pays by the number, and the version says which one it was. */
    record Opened(BankAccount account, Summary summary) {
    }

    Optional<Summary> summary(UUID provider);

    Optional<Opened> open(UUID provider);

    /** @return the new version */
    long save(UUID provider, BankAccount account, Instant now);

    void erase(UUID provider);
}
