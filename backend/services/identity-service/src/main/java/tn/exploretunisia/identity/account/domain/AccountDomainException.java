package tn.exploretunisia.identity.account.domain;

import tn.exploretunisia.commons.error.DomainException;

import java.util.Collection;

public class AccountDomainException extends DomainException {

    private AccountDomainException(String code, String message) {
        super(code, message);
    }

    public static AccountDomainException staff() {
        return new AccountDomainException("STAFF_ACCOUNT", "Accounts of the staff are managed in the login server only");
    }

    public static AccountDomainException loginAgain() {
        return new AccountDomainException("LOGIN_AGAIN", "Sign in again first: this needs a login of the last five minutes");
    }

    public static AccountDomainException inUse(Collection<String> obstacles) {
        return new AccountDomainException("ACCOUNT_IN_USE", "The account cannot be closed yet: " + String.join(", ", obstacles));
    }

    public static AccountDomainException unchanged() {
        return new AccountDomainException("ACCOUNT_STATE_CONFLICT", "The account is already in this state");
    }
}
