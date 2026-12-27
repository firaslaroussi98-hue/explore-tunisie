package tn.exploretunisia.payment.earnings.domain;

import tn.exploretunisia.commons.error.DomainException;

public class EarningsException extends DomainException {

    private EarningsException(String code, String message) {
        super(code, message);
    }

    public static EarningsException aboveBalance() {
        return new EarningsException("PAYOUT_ABOVE_BALANCE", "The provider is not owed that much");
    }

    public static EarningsException keyReused() {
        return new EarningsException("IDEMPOTENCY_KEY_REUSED", "This Idempotency-Key was already used for another payout");
    }

    public static EarningsException alreadyReversed() {
        return new EarningsException("PAYOUT_ALREADY_REVERSED", "This payout was already taken back");
    }

    public static EarningsException invalidHolder() {
        return new EarningsException("INVALID_ACCOUNT_HOLDER", "Give the name of the account holder as the bank knows it");
    }

    public static EarningsException invalidAccount() {
        return new EarningsException("INVALID_ACCOUNT_NUMBER", "This is not the number of a Tunisian bank account");
    }

    public static EarningsException loginAgain() {
        return new EarningsException("LOGIN_AGAIN", "Sign in again first: this needs a login of the last five minutes");
    }

    public static EarningsException accountChanged() {
        return new EarningsException("PAYOUT_ACCOUNT_CHANGED", "The provider changed the bank details since you opened them");
    }

    /** Finance staff may also be a provider. */
    public static EarningsException own() {
        return new EarningsException("OWN_EARNINGS", "Another member of the team must handle this money");
    }
}
