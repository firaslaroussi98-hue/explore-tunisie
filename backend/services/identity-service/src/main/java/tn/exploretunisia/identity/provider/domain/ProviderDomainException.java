package tn.exploretunisia.identity.provider.domain;

import tn.exploretunisia.commons.error.DomainException;

/** A provider or verification rule was broken. The code is stable and translatable. */
public class ProviderDomainException extends DomainException {

    public ProviderDomainException(String errorCode, String message) {
        super(errorCode, message);
    }
}
