package tn.exploretunisia.catalog.shared.domain;

import tn.exploretunisia.commons.error.DomainException;

/** About categories and destinations. */
public class CatalogDomainException extends DomainException {

    private CatalogDomainException(String code, String message) {
        super(code, message);
    }

    public static CatalogDomainException addressTaken(String address) {
        return new CatalogDomainException("ADDRESS_TAKEN", "Another page already has the address " + address);
    }
}
