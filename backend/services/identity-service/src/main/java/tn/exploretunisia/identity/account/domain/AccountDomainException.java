package tn.exploretunisia.identity.account.domain;

import tn.exploretunisia.commons.error.DomainException;

public class AccountDomainException extends DomainException {

    private AccountDomainException(String code, String message) {
        super(code, message);
    }

    public static AccountDomainException staff() {
        return new AccountDomainException("STAFF_ACCOUNT", "Accounts of the staff are managed in the login server only");
    }

    public static AccountDomainException unchanged() {
        return new AccountDomainException("ACCOUNT_STATE_CONFLICT", "The account is already in this state");
    }
}
