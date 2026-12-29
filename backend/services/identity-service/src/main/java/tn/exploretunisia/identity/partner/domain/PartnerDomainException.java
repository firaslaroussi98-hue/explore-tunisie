package tn.exploretunisia.identity.partner.domain;

import tn.exploretunisia.commons.error.DomainException;

public class PartnerDomainException extends DomainException {

    public PartnerDomainException(String errorCode, String message) {
        super(errorCode, message);
    }
}
