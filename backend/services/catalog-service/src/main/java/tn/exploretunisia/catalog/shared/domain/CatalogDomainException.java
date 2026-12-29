package tn.exploretunisia.catalog.shared.domain;

import tn.exploretunisia.commons.error.DomainException;

/** About categories, regions and destinations. */
public class CatalogDomainException extends DomainException {

    private CatalogDomainException(String code, String message) {
        super(code, message);
    }

    public static CatalogDomainException addressTaken(String address) {
        return new CatalogDomainException("ADDRESS_TAKEN", "Another page already has the address " + address);
    }

    public static CatalogDomainException ended() {
        return new CatalogDomainException("RECORD_ENDED", "It has ended: a super administrator can restore it from the archive");
    }

    public static CatalogDomainException regionUnavailable() {
        return new CatalogDomainException("REGION_UNAVAILABLE", "This region cannot be chosen");
    }

    public static CatalogDomainException notEnded() {
        return new CatalogDomainException("NOT_ENDED", "It has not ended, so there is nothing to restore");
    }
}
