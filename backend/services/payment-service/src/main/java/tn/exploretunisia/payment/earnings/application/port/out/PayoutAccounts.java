package tn.exploretunisia.payment.earnings.application.port.out;

import tn.exploretunisia.payment.earnings.domain.BankAccount;
import tn.exploretunisia.payment.earnings.domain.Payee;

import java.time.Instant;
import java.util.Optional;

/** Bank details, encrypted before they are stored. */
public interface PayoutAccounts {

    /** What may be shown without opening it. */
    record Summary(String lastDigits, long version, Instant changedAt) {
    }

    /** Both of the same moment: finance pays by the number, and the version says which one it was. */
    record Opened(BankAccount account, Summary summary) {
    }

    Optional<Summary> summary(Payee payee);

    Optional<Opened> open(Payee payee);

    /** @return the new version */
    long save(Payee payee, BankAccount account, Instant now);

    void erase(Payee payee);
}
